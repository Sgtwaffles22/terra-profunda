package descent.api;

import descent.Gates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.dimension.DimensionType;

/** Position-aware gameplay checks. Never use the result to look up a world or store a position. */
public final class NetherRegion {
  public static final int TOP = -1000;

  private static final ResourceKey<DimensionType> DEEP =
      ResourceKey.create(Registries.DIMENSION_TYPE, ResourceLocation.parse("descent:deep"));

  private NetherRegion() {}

  /** True in the original Nether and in the underground Nether of The Long Descent. */
  public static boolean isNether(LevelReader world, BlockPos pos) {
    if (world instanceof ServerLevelAccessor server)
      return dimensionAt(server, pos.getY()) == Level.NETHER;
    // Clients receive the dimension type, but have no server chunk generator.
    if (world instanceof Level level) {
      return level.dimension() == Level.NETHER
          || (level.dimension() == Level.OVERWORLD
              && level.dimensionTypeRegistration().is(DEEP)
              && pos.getY() <= TOP
              && pos.getY() >= level.getMinBuildHeight());
    }
    return false;
  }

  /** Returns the local dimension for a block Y, including during world generation. */
  public static ResourceKey<Level> dimensionAt(ServerLevelAccessor world, int blockY) {
    var level = world.getLevel();
    if (blockY <= TOP && blockY >= level.getMinBuildHeight() && Gates.active(level))
      return Level.NETHER;
    return level.dimension();
  }
}
