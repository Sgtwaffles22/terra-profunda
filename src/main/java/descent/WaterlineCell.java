package descent;

import java.util.Arrays;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Reuse one native interpolation cell for adjacent members of an island survey. */
public final class WaterlineCell extends NoiseChunk {
  public interface Source {
    Aquifer.FluidPicker descent$waterlineFluids();
  }

  // An empty structure contribution, like a standalone sea-level height lookup.
  private static <T> it.unimi.dsi.fastutil.objects.ObjectListIterator<T> emptyPieces() {
    return it.unimi.dsi.fastutil.objects.ObjectLists.<T>emptyList().listIterator();
  }

  private WaterlineCell(RandomState random, int x, int z, NoiseSettings slice,
      NoiseGeneratorSettings settings, Aquifer.FluidPicker fluids) {
    super(1, random, x, z, slice, new Beardifier(emptyPieces(), emptyPieces()),
        settings, fluids, Blender.empty());
  }

  static boolean sample(NoiseBasedChunkGenerator gen, RandomState random, LevelHeightAccessor bounds,
      int x, int z, int[] heights) {
    if (!((Object) gen instanceof Source source)) return false;
    var settings = gen.generatorSettings().value();
    var slice = settings.noiseSettings().clampToHeightAccessor(bounds);
    if (slice.getCellWidth() != 4 || slice.getCellHeight() != 8
        || slice.minY() != 48 || slice.height() != 32) return false;
    int left = x & ~3, north = z & ~3;
    var cell = new WaterlineCell(random, left, north, slice, settings, source.descent$waterlineFluids());
    cell.scan(left, north, settings, heights);
    return true;
  }

  private void scan(int x, int z, NoiseGeneratorSettings settings, int[] heights) {
    var floor = Heightmap.Types.OCEAN_FLOOR_WG.isOpaque();
    Arrays.fill(heights, 47);
    int remaining = 0xffff;
    initializeForFirstCellX();
    try {
      advanceCellX(0);
      for (int section = 3; section >= 0 && remaining != 0; section--) {
        selectCellYZ(section, 0);
        for (int row = 7; row >= 0 && remaining != 0; row--) {
          int y = 48 + section * 8 + row;
          updateForY(y, row * .125);
          for (int dx = 0; dx < 4; dx++) {
            if ((remaining & (0x1111 << dx)) == 0) continue;
            updateForX(x + dx, dx * .25);
            for (int dz = 0; dz < 4; dz++) {
              int index = dz * 4 + dx;
              if ((remaining & (1 << index)) == 0) continue;
              updateForZ(z + dz, dz * .25);
              var state = getInterpolatedState();
              if (floor.test(state == null ? settings.defaultBlock() : state)) {
                heights[index] = y;
                remaining &= ~(1 << index);
              }
            }
          }
        }
      }
    } finally {
      stopInterpolation();
    }
  }
}
