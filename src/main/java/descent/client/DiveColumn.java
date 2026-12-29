package descent.client;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.ChunkAccess;

/** A camera's vertical water path. The client doesn't receive the ocean-floor heightmap. */
public final class DiveColumn {
  private DiveColumn() {}

  public static boolean open(ChunkAccess chunk, BlockPos p, int sea) {
    if (chunk == null || p.getY() >= sea || p.getY() < chunk.getMinBuildHeight()) return false;
    int x = p.getX(), z = p.getZ(), top = sea - 1;
    // Surface climate persists even where the deep biome changes at a wall or cave.
    if (!chunk.getNoiseBiome(x >> 2, top >> 2, z >> 2).is(BiomeTags.IS_OCEAN)) return false;
    x &= 15;
    z &= 15;
    for (int y = p.getY(); y <= top; ) {
      var section = chunk.getSection(chunk.getSectionIndex(y));
      int end = Math.min(y | 15, top);
      if (section.hasOnlyAir()) return false;
      // The bulk of a trench is single-palette water. Only inspect mixed sections.
      if (section.getStates().maybeHas(state -> !state.getFluidState().is(FluidTags.WATER))) {
        for (int i = y; i <= end; ++i) {
          if (section.getFluidState(x, i & 15, z).is(FluidTags.WATER)) continue;
          if (i >= 0 && i > p.getY() && section.getBlockState(x, i & 15, z).is(BlockTags.ICE))
            continue;
          return false;
        }
      }
      y = end + 1;
    }
    return true;
  }
}
