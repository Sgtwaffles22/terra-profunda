package testmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import terra.PreviewGrid;
import terra.Strata;

/** Check entire columns on both sides of a chunk corner after a preview pass.
 * Compare the printed block fingerprint with the same seed on the prior build. */
public final class SeamProbe {
  public static void verify(ServerLevel level, int cx, int cz) {
    if (level.getMinBuildHeight() != -2032 || level.getMaxBuildHeight() != 768)
      throw new AssertionError("Unexpected height range");
    var src = level.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) src.getGenerator();
    var model = ((Strata)gen.getBiomeSource()).mountains;
    var state = src.randomState();
    int comparisons = 0;
    for (int detail = 0; detail < 3; detail++) {
      int step = 2 << detail;
      try (var grid = new PreviewGrid(gen, state, detail)) {
        for (int i = 0; i < 256; i++) {
          // Alternate sides and signs so a previous cell cannot mask a seam.
          int x = cx + ((i & 1) == 0 ? i / 2 % 8 : -1 - i / 2 % 8) * step;
          int z = cz + (i / 16 - 8) * step;
          int peak = model.surface(state.sampler(), x, z);
          if (peak < 62 || peak >= 320) continue;
          int actual = PreviewGrid.surface(gen, state, level, model, x, z);
          int full = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
          if (actual != full)
            throw new AssertionError("Preview seam at " + x + "," + z + ": " + actual + "/" + full);
          comparisons++;
        }
      }
    }
    var pos = new BlockPos.MutableBlockPos();
    long hash = 1;
    int columns = 0;
    for (int dx = -1; dx <= 0; dx++)
      for (int dz = -1; dz <= 0; dz++) {
        var chunk = level.getChunk((cx >> 4) + dx, (cz >> 4) + dz, ChunkStatus.CARVERS, true);
        for (int x = 0; x < 16; x++)
          for (int z = 0; z < 16; z++) {
            for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
              pos.set(cx + 16 * dx + x, y, cz + 16 * dz + z);
              hash = 31 * hash + Block.getId(chunk.getBlockState(pos));
            }
            columns++;
          }
      }
    System.out.printf("PROBE seam %d,%d queries=%d blocks=%d hash=%016x%n",
        cx,cz,comparisons,columns * level.getHeight(),hash);
  }
}
