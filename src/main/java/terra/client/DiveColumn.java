package terra.client;

import terra.internal.terracore.WaterColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;

/** A camera's vertical water path. The client doesn't receive the ocean-floor heightmap. */
public final class DiveColumn {
  private DiveColumn() {}

  public static boolean open(ChunkAccess chunk, BlockPos p, int sea) {
    int x = p.getX(), y = p.getY(), z = p.getZ();
    if (chunk == null || y >= sea || y < chunk.getMinBuildHeight()) return false;
    return WaterColumns.oceanAtSurface(chunk, x, z, sea)
        && WaterColumns.firstObstruction(chunk, x, z, y, sea, true) == sea;
  }
}
