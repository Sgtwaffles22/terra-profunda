package testmod;

import static net.minecraft.world.level.chunk.PalettedContainer.Strategy.SECTION_STATES;
import static testmod.Probe.require;

import descent.DeepSections;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.*;

final class PerfChecks {
  static void run(ServerLevel level) {
    var registry = Block.BLOCK_STATE_REGISTRY;
    var air = Blocks.AIR.defaultBlockState();
    var stone = Blocks.STONE.defaultBlockState();
    var sample = new PalettedContainer<>(registry, air, SECTION_STATES);
    sample.set(0, 0, 0, stone);
    var view = DeepSections.view(sample);
    require(view != null && DeepSections.pack(view) != null, "missing compact view");
    DeepSections.SAVING.set(true);
    try {
      var packed = sample.pack(registry, SECTION_STATES);
      require(packed.paletteEntries().getFirst() == air, "fast path did not preserve order");
      sample.set(0, 0, 0, air);
      require(packed.storage().orElseThrow().findFirst().orElseThrow() == 1, "snapshot alias");
      require(DeepSections.pack(DeepSections.view(sample)) == null, "unused palette entry");
      require(sample.pack(registry, SECTION_STATES).paletteEntries().size() == 1, "fallback");
      for (int i = 0; i < 32; i++) sample.set(i & 15, i >> 4, 1, registry.byId(i));
      require(DeepSections.pack(DeepSections.view(sample)) == null, "wide palette");
    } finally {
      DeepSections.SAVING.remove();
    }
    int matches = 0, eligible = 0;
    for (int cx = -1; cx < 1; cx++) {
      var chunk = level.getChunk(cx, 0);
      System.out.println(
          "PROBE spawn chunk available "
              + (level.getChunkSource().getChunkNow(cx, 0) != null)
              + " deep "
              + descent.Depth.matches(level));
      for (var section : chunk.getSections()) {
        if (DeepSections.pack(DeepSections.view(section.getStates())) != null) eligible++;
        for (int j = 0; j < 4096; j++) {
          int x = j & 15, y = j >> 8, z = (j >> 4) & 15;
          require(
              DeepSections.randomState(section, x, y, z) == section.getBlockState(x, y, z),
              "random tick mismatch");
        }
      }
      for (int y = level.getMinBuildHeight(); y < -64; y += 3)
        for (int x = 0; x < 16; x++) {
          var p = new BlockPos(cx * 16 + x, y, 7);
          var fast = DeepSections.uniform(level, p);
          if (fast != null) {
            require(fast.equals(level.getBiome(p)), "spawn mismatch");
            matches++;
          }
        }
    }
    require(matches > 0 && eligible > 0, "fast path inactive " + matches + " " + eligible);
    System.out.println(
        "PROBE tick reads, packing and spawn checks passed, uniform="
            + matches
            + " compact="
            + eligible);
  }
}
