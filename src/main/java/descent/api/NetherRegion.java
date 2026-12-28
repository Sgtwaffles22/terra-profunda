package descent.api;

import descent.Gates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.dimension.DimensionType;

/** Position-aware gameplay checks. Never use the result to look up a world or store a position. */
public final class NetherRegion {
  /** Highest possible boundary, retained for fast rejection and API compatibility. */
  public static final int TOP = -1000;

  /** One below the build floor if this preset uses a separate Nether. */
  public static int top(Level level) {
    return descent.Depth.netherTop(level);
  }

  private NetherRegion() {}

  /** True in the original Nether and in the underground Nether of The Long Descent. */
  public static boolean isNether(LevelReader world, BlockPos pos) {
    if (world instanceof ServerLevelAccessor server)
      return dimensionAt(server, pos.getY()) == Level.NETHER;
    // Clients receive the dimension type, but have no server chunk generator.
    if (world instanceof Level level) {
      return level.dimension() == Level.NETHER
          || (level.dimension() == Level.OVERWORLD
              && descent.Depth.matches(level)
              && pos.getY() <= top(level)
              && pos.getY() >= level.getMinBuildHeight());
    }
    return false;
  }

  /** Only the underground region. Leave other dimensions' own gameplay rules intact. */
  public static boolean underground(LevelReader world, BlockPos pos) {
    return pos.getY() <= TOP
        && world instanceof Level level
        && level.dimension() == Level.OVERWORLD
        && isNether(level, pos);
  }

  /**
   * Local gameplay flags for position-aware integrations. Never use for height or teleport math.
   */
  public static DimensionType mechanicsAt(Level level, BlockPos pos) {
    if (underground(level, pos)) {
      var nether =
          level
              .registryAccess()
              .registryOrThrow(Registries.DIMENSION_TYPE)
              .get(net.minecraft.world.level.dimension.BuiltinDimensionTypes.NETHER);
      if (nether != null) return nether;
    }
    return level.dimensionType();
  }

  /** Returns the local dimension for a block Y, including during world generation. */
  public static ResourceKey<Level> dimensionAt(ServerLevelAccessor world, int blockY) {
    var level = world.getLevel();
    if (blockY <= TOP
        && blockY >= level.getMinBuildHeight()
        && Gates.integrated(level)
        && blockY <= top(level)) return Level.NETHER;
    return level.dimension();
  }
}
