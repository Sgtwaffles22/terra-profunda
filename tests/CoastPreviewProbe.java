package testmod;

import terra.HighlandSupport;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** Run on the server thread of a disposable Ascension Large Oceans world. */
public final class CoastPreviewProbe {
  public static void verify(ServerLevel level) {
    if (level.getSeed() != 6965325132198532936L) throw new AssertionError("wrong test seed");
    var terrain = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
    var state = level.getChunkSource().randomState();
    // Unmodified base heights exclude the mountain overlay and its corrections.
    var bounds = LevelHeightAccessor.create(-64, 384);
    int[] heights = new int[128 * 128], corrected = new int[heights.length];
    int samples = 0, changed = 0;
    long hash = 0;
    for (int i = 0; i < heights.length; i++) {
      int x = 256 + 4 * (i & 127), z = -320 + 4 * (i >> 7);
      int h =
          heights[i] = terrain.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, bounds, state);
      if (h <= 65) continue;
      int actual = corrected[i] = HighlandSupport.corrected(terrain, state, x, z, h);
      samples++;
      if (actual != h) changed++;
      hash = hash * 31 + actual;
    }
    if (samples != 6340 || changed != 29 || hash != 8821904959863660304L)
      throw new AssertionError("5.0.7 coastal reference " + samples + " " + changed + " " + hash);
    for (int i = heights.length - 1; i >= 0; i--) {
      if (heights[i] <= 65) continue;
      int x = 256 + 4 * (i & 127), z = -320 + 4 * (i >> 7);
      if (HighlandSupport.corrected(terrain, state, x, z, heights[i]) != corrected[i])
        throw new AssertionError("order changed coastal preview " + x + " " + z);
    }
  }
}
