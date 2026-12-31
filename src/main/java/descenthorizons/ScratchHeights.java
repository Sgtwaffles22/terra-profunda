package descenthorizons;

import descent.Depth;
import descenthorizons.mixin.MapAccess;
import java.util.Set;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;

/** Rebuild the maps DH requests on its temporary chunks. No cross-pass state. */
public final class ScratchHeights {
  private ScratchHeights() {}

  public static boolean prime(Object level, ChunkAccess chunk, Set<Heightmap.Types> requested) {
    if (!(level instanceof Level world)
        || !Depth.matches(world)
        || chunk.getClass() != ProtoChunk.class
        || !Depth.supported(chunk.getMinBuildHeight())
        || requested.isEmpty()
        || requested.size() > 16) return false;

    var sections = chunk.getSections();
    int first = chunk.getHighestFilledSectionIndex();
    if (first < 0 || first >= sections.length) return false;
    var uniform = new BlockState[first + 1];
    var water = Blocks.WATER.defaultBlockState();
    var air = Blocks.AIR.defaultBlockState();
    for (int i = first; i >= 0; i--) {
      var section = sections[i];
      if (section == null || section.getClass() != LevelChunkSection.class) return false;
      if (section.hasOnlyAir()) {
        if (!section.maybeHas(s -> s != air)) uniform[i] = air;
      } else if (LodLookups.uniformWater(section)) uniform[i] = water;
    }
    var types = requested.toArray(Heightmap.Types[]::new);
    var maps = new MapAccess[types.length];
    for (int i = 0; i < types.length; i++) {
      if (!(chunk.getOrCreateHeightmapUnprimed(types[i]) instanceof MapAccess map)) return false;
      maps[i] = map;
    }
    int base = chunk.getMinBuildHeight();
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        int pending = (1 << types.length) - 1;
        for (int i = first; i >= 0 && pending != 0; i--) {
          var same = uniform[i];
          if (same == air) continue;
          // In an all-water section each predicate has the same result at
          // every height. Only the highest position can contribute.
          for (int y = 15; y >= (same == null ? 0 : 15) && pending != 0; y--) {
            var state = same == null ? sections[i].getBlockState(x, y, z) : same;
            if (state.is(Blocks.AIR)) continue;
            for (int bits = pending; bits != 0; bits &= bits - 1) {
              int m = Integer.numberOfTrailingZeros(bits);
              if (types[m].isOpaque().test(state)) {
                maps[m].descentHorizons$setHeight(x, z, base + 16 * i + y + 1);
                pending &= ~(1 << m);
              }
            }
          }
        }
        // Preserve native handling of incomplete columns and missing terrain.
        if (pending != 0) return false;
      }
    return true;
  }
}
