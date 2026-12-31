package testmod;

import descent.WaterlineCell;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.*;

/** Compare every column with native sampling, including negative cells and ocean masks. */
public class WaterlineTest {
  public static void check(ServerLevel level) throws Exception {
    var method = WaterlineCell.class.getDeclaredMethod("sample", NoiseBasedChunkGenerator.class,
        RandomState.class, LevelHeightAccessor.class, int.class, int.class, int[].class);
    method.setAccessible(true);
    var gen = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
    var random = level.getChunkSource().randomState();
    var slice = LevelHeightAccessor.create(48, 32);
    int[] heights = new int[16];
    int count = 0;
    for (int i = 0; i < 160; i++) {
      int x = i < 48 ? 3648 + i % 8 * 4 : i < 80 ? -132 + i % 6 * 4 : (i - 120) * 172;
      int z = i < 48 ? 4192 + i / 8 * 4 : i < 80 ? 236 + (i - 48) / 6 * 4 : (119 - i) * 248;
      if (!(boolean) method.invoke(null, gen, random, slice, x + 1, z + 3, heights))
        throw new AssertionError("batch inactive");
      for (int j = 0; j < 16; j++) {
        int u = x + j % 4, v = z + j / 4;
        int expected = gen.getBaseHeight(u, v, Heightmap.Types.OCEAN_FLOOR_WG, slice, random) - 1;
        if (heights[j] != expected)
          throw new AssertionError("height mismatch at " + u + "," + v + " " + heights[j] + "/" + expected);
        count++;
      }
    }
    System.out.println("PROBE native waterline matched " + count);
  }
}
