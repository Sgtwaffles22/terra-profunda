package testmod;

import descent.DeepSections;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunkSection;

/** Compare every live position after each palette resize, including the global palette. */
public final class SectionReadCheck {
  public static void run(ServerLevel level) {
    var section = new LevelChunkSection(level.registryAccess().registryOrThrow(Registries.BIOME));
    var states = section.getStates();
    var widths = new java.util.TreeSet<Integer>();
    for (int bound : new int[] {1, 12, 24, 50, 100, 200, 300}) {
      for (int j = 0; j < 4096; ++j)
        states.set(j & 15, j >> 8, (j >> 4) & 15, Block.BLOCK_STATE_REGISTRY.byId((j * 43) % bound));
      widths.add(DeepSections.view(states).descent$bits().getBits());
      for (int j = 0; j < 4096; ++j) {
        int x = j & 15, y = j >> 8, z = (j >> 4) & 15;
        if (DeepSections.randomState(section, x, y, z) != section.getBlockState(x, y, z))
          throw new AssertionError("stale read at " + j + " of " + bound);
      }
    }
    if (!widths.containsAll(java.util.List.of(0,4,5,6,7,8)) || widths.last() <= 8)
      throw new AssertionError(widths);
    System.out.println("PROBE live state read comparisons 28672 at widths " + widths);
  }
}
