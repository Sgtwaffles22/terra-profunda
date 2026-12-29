package descent;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Test the untouched terrain first. Coordinates stay inside one chunk, including the door landings.
 */
final class OutpostSite {
  static final int NONE = Integer.MIN_VALUE;
  private final ChunkAccess chunk;

  OutpostSite(ChunkAccess chunk) {
    this.chunk = chunk;
  }

  private BlockState at(int x, int y, int z) {
    return chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x, y & 15, z);
  }

  private static boolean rock(BlockState state) {
    return state.isSolid()
        && state.isCollisionShapeFullBlock(
            net.minecraft.world.level.EmptyBlockGetter.INSTANCE, net.minecraft.core.BlockPos.ZERO)
        && state.getFluidState().isEmpty()
        && !state.hasBlockEntity()
        && !(state.getBlock() instanceof FallingBlock);
  }

  // Only these small decorations can be cleared inside the building. They
  // never count as load-bearing blocks, and fluids are never replaceable.
  static boolean clear(BlockState state) {
    return state.isAir()
        || state.is(Blocks.CRIMSON_ROOTS)
        || state.is(Blocks.WARPED_ROOTS)
        || state.is(Blocks.FIRE)
        || state.is(Blocks.SOUL_FIRE);
  }

  private boolean landing(int x, int y, int z) {
    // Allow a one-block step through the two-wide door.
    for (int h = 1; h >= -1; h--) {
      var step = at(x, y + h, z);
      if (step.isAir()) continue;
      return rock(step) && at(x, y + h + 1, z).isAir() && at(x, y + h + 2, z).isAir();
    }
    return false;
  }

  // No writes until all 196 columns pass. A short brick footing can follow
  // a step in the rock, but must never bridge a ravine or a liquid.
  private boolean fits(int y) {
    if (!(landing(7, y, 0) && landing(8, y, 0)
        || landing(7, y, 15) && landing(8, y, 15)
        || landing(0, y, 7) && landing(0, y, 8)
        || landing(15, y, 7) && landing(15, y, 8))) return false;
    for (int x = 1; x <= 14; x++)
      for (int z = 1; z <= 14; z++) {
        int h = 8;
        if (!at(x, y + h, z).isAir()) return false;
        while (h >= -4 && clear(at(x, y + h, z))) h--;
        if (h > 4 || h < -4) return false;
        int bottom = Math.min(-1, h) - 2;
        for (; h >= bottom; h--) if (!rock(at(x, y + h, z))) return false;
      }
    return true;
  }

  int find(int top) {
    for (int y = top - 12; y >= NetherTerrain.SEA + 7; y--) {
      if (!at(8, y + 5, 8).isAir() || !rock(at(8, y - 4, 8))) continue;
      if (fits(y)) return y;
    }
    return NONE;
  }
}
