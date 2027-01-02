package terra;

import java.util.Arrays;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Reuse one native interpolation cell for adjacent members of an island survey. */
public final class WaterlineCell extends NoiseChunk {
  public interface Source {
    Aquifer.FluidPicker terra$waterlineFluids();
  }

  // An empty structure contribution, like a standalone sea-level height lookup.
  private static <T> it.unimi.dsi.fastutil.objects.ObjectListIterator<T> emptyPieces() {
    return it.unimi.dsi.fastutil.objects.ObjectLists.<T>emptyList().listIterator();
  }

  private WaterlineCell(
      RandomState random,
      int x,
      int z,
      NoiseSettings slice,
      NoiseGeneratorSettings settings,
      Aquifer.FluidPicker fluids) {
    this(random, x, z, slice, settings, fluids, 1);
  }

  private WaterlineCell(
      RandomState random,
      int x,
      int z,
      NoiseSettings slice,
      NoiseGeneratorSettings settings,
      Aquifer.FluidPicker fluids,
      int width) {
    super(
        width,
        random,
        x,
        z,
        slice,
        new Beardifier(emptyPieces(), emptyPieces()),
        settings,
        fluids,
        Blender.empty());
  }

  static boolean sample(
      NoiseBasedChunkGenerator gen,
      RandomState random,
      LevelHeightAccessor bounds,
      int x,
      int z,
      int[] heights) {
    if (!((Object) gen instanceof Source source)) return false;
    var settings = gen.generatorSettings().value();
    var slice = settings.noiseSettings().clampToHeightAccessor(bounds);
    if (slice.getCellWidth() != 4
        || slice.getCellHeight() != 8
        || slice.minY() != 48
        || slice.height() != 32) return false;
    int left = x & ~3, north = z & ~3;
    var cell =
        new WaterlineCell(random, left, north, slice, settings, source.terra$waterlineFluids());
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

  // Batch the sixteen 4-block grid nodes in a chunk. Read every vertical
  // block at each node, including thin gaps between density samples.
  static boolean grid(
      NoiseBasedChunkGenerator gen,
      RandomState random,
      LevelHeightAccessor bounds,
      int x,
      int z,
      long[] mask) {
    if (!((Object) gen instanceof Source source)) return false;
    var settings = gen.generatorSettings().value();
    var slice = settings.noiseSettings().clampToHeightAccessor(bounds);
    if (slice.getCellWidth() != 4
        || slice.getCellHeight() != 8
        || slice.minY() != 64
        || slice.height() != 256) return false;
    var cell =
        new WaterlineCell(random, x, z, slice, settings, source.terra$waterlineFluids(), 4);
    cell.gridBands(x, z, settings, mask);
    return true;
  }

  private void gridBands(int x, int z, NoiseGeneratorSettings settings, long[] mask) {
    Arrays.fill(mask, 0);
    initializeForFirstCellX();
    try {
      for (int dx = 0; dx < 4; dx++) {
        advanceCellX(dx);
        for (int dz = 0; dz < 4; dz++) {
          int index = 4 * (dx + 4 * dz);
          for (int section = 31; section >= 0; section--) {
            selectCellYZ(section, dz);
            for (int row = 7; row >= 0; row--) {
              int offset = section * 8 + row;
              updateForY(64 + offset, row * .125);
              updateForX(x + 4 * dx, 0);
              updateForZ(z + 4 * dz, 0);
              var state = getInterpolatedState();
              if ((state == null ? settings.defaultBlock() : state).blocksMotion())
                mask[index + (offset >> 6)] |= 1L << (offset & 63);
            }
          }
        }
        swapSlices();
      }
    } finally {
      stopInterpolation();
    }
  }

  static boolean support(
      NoiseBasedChunkGenerator gen,
      RandomState random,
      LevelHeightAccessor bounds,
      int x,
      int z,
      long[] mask) {
    if (!((Object) gen instanceof Source source)) return false;
    var settings = gen.generatorSettings().value();
    var slice = settings.noiseSettings().clampToHeightAccessor(bounds);
    if (slice.getCellWidth() != 4
        || slice.getCellHeight() != 8
        || slice.minY() != 64
        || slice.height() != 256) return false;
    x &= ~3;
    z &= ~3;
    var cell = new WaterlineCell(random, x, z, slice, settings, source.terra$waterlineFluids());
    cell.solidBands(x, z, settings, mask);
    return true;
  }

  private void solidBands(int x, int z, NoiseGeneratorSettings settings, long[] mask) {
    Arrays.fill(mask, 0);
    initializeForFirstCellX();
    try {
      advanceCellX(0);
      for (int section = 31; section >= 0; section--) {
        selectCellYZ(section, 0);
        for (int row = 7; row >= 0; row--) {
          int offset = section * 8 + row;
          updateForY(64 + offset, row * .125);
          for (int dx = 0; dx < 4; dx++) {
            updateForX(x + dx, dx * .25);
            for (int dz = 0; dz < 4; dz++) {
              updateForZ(z + dz, dz * .25);
              var state = getInterpolatedState();
              if ((state == null ? settings.defaultBlock() : state).blocksMotion())
                mask[4 * (dz * 4 + dx) + (offset >> 6)] |= 1L << (offset & 63);
            }
          }
        }
      }
    } finally {
      stopInterpolation();
    }
  }

  // DH visits a square lattice in two passes. One NoiseChunk can compute all
  // the native grid heights in this chunk with the same interpolation as a
  // standalone column. Y63 is reserved for confirmed surface water. A zero
  // or uncertain near-shore result still takes the full native query.
  static void preview(
      NoiseBasedChunkGenerator gen, RandomState random, int x, int z, int step, int[] heights, long[] bands) {
    if (!((Object) gen instanceof Source source)) return;
    var settings = gen.generatorSettings().value();
    var noise = settings.noiseSettings();
    if (noise.getCellWidth() != 4
        || noise.getCellHeight() != 8
        || noise.minY() != -64
        || noise.height() != 384
        || settings.seaLevel() != 63) return;
    int width = step == 8 ? 3 : 4;
    var slice = noise.clampToHeightAccessor(LevelHeightAccessor.create(56, 264));
    var cell =
        new WaterlineCell(random, x, z, slice, settings, source.terra$waterlineFluids(), width);
    cell.surfaceGrid(x, z, width, settings, step, heights, bands);
  }

  private void surfaceGrid(
      int x, int z, int width, NoiseGeneratorSettings settings, int step, int[] heights, long[] bands) {
    int stride = 16 / step;
    initializeForFirstCellX();
    try {
      for (int cx = 0; cx < width; cx++) {
        advanceCellX(cx);
        // At 8-block spacing only the even cells contain requested columns.
        if ((cx * 4) % step == 0) {
          for (int cz = 0; cz < width; cz += Math.max(1, step / 4)) {

            int base = 4 * cx / step + 4 * cz / step * stride;
            int left = x + 4 * cx, north = z + 4 * cz;
            boolean empty =
                step == 2
                    ? fineCell(left, north, cz, base, settings, heights)
                    : coarseCell(left, north, cz, base, settings, heights, bands);
            if (empty) waterline(left, north, cz, base, stride, step, heights);
          }
        }
        swapSlices();
      }
    } finally {
      stopInterpolation();
    }
  }

  // Four samples share a vertical interpolation. Clear the corresponding
  // bit on a break and skip an entire X update when both Z points are done.
  private boolean fineCell(
      int x, int z, int cz, int base, NoiseGeneratorSettings settings, int[] heights) {
    int active = 15;
    var opaque = Heightmap.Types.WORLD_SURFACE_WG.isOpaque();
    for (int section = 32; section > 0 && active != 0; section--) {
      selectCellYZ(section, cz);
      for (int row = 7; row >= 0 && active != 0; row--) {
        int y = 56 + 8 * section + row;
        updateForY(y, row * .125);
        for (int ix = 0; ix < 2; ix++) {
          if ((active & (3 << (2 * ix))) == 0) continue;
          updateForX(x + 2 * ix, ix * .5);
          for (int iz = 0; iz < 2; iz++) {
            int bit = 1 << (2 * ix + iz);
            if ((active & bit) == 0) continue;
            int i = base + ix + 8 * iz;
            updateForZ(z + 2 * iz, iz * .5);
            var block = getInterpolatedState();
            if (block == null) block = settings.defaultBlock();
            if (heights[i] == 0 && opaque.test(block)) heights[i] = y + 1;
            if (heights[i] > 0 && !block.blocksMotion()) {
              heights[i] = -heights[i];
              active &= ~bit;
            }
          }
        }
      }
    }
    return heights[base] == 0 || heights[base + 1] == 0
        || heights[base + 8] == 0 || heights[base + 9] == 0;
  }

  // Both coarse grids visit one point per selected cell. Keep four 64-bit
  // words for Y64..319 so the support walk can reuse the exact column.
  private boolean coarseCell(
      int x, int z, int cz, int i, NoiseGeneratorSettings settings, int[] heights, long[] bands) {
    int height = 0;
    var opaque = Heightmap.Types.WORLD_SURFACE_WG.isOpaque();
    for (int section = 32; section > 0; section--) {
      selectCellYZ(section, cz);
      for (int row = 7; row >= 0; row--) {
        int y = 56 + 8 * section + row;
        updateForY(y, row * .125);
        updateForX(x, 0);
        updateForZ(z, 0);
        var block = getInterpolatedState();
        if (block == null) block = settings.defaultBlock();
        if (height == 0 && opaque.test(block)) height = y + 1;
        if (block.blocksMotion()) {
          bands[i * 4 + ((y - 64) >> 6)] |= 1L << (y & 63);
        } else if (height > 0) {
          height = -height;
          if (height >= -72) {
            heights[i] = height; // Low gaps always take the full native query.
            return false;
          }
        }
      }
    }
    heights[i] = height;
    return height == 0;
  }

  // The extra section starts at Y56. Only inspect columns still empty above
  // Y63. A null state means default rock. Leave ambiguous samples at zero.
  private void waterline(int x, int z, int cz, int base, int stride, int step, int[] heights) {
    selectCellYZ(0, cz);
    for (int dx = 0; dx < 4; dx += step) {
      for (int dz = 0; dz < 4; dz += step) {
        int i = base + dx / step + dz / step * stride;
        if (heights[i] != 0) continue;
        updateForY(63, 7 * .125);
        updateForX(x + dx, dx * .25);
        updateForZ(z + dz, dz * .25);
        var above = getInterpolatedState();
        if (above == null || !above.isAir()) continue;
        updateForY(62, 6 * .125);
        updateForX(x + dx, dx * .25);
        updateForZ(z + dz, dz * .25);
        var surface = getInterpolatedState();
        if (surface != null && surface.is(net.minecraft.world.level.block.Blocks.WATER))
          heights[i] = 63;
      }
    }
  }
  // Sample only the waterline and the air above it. A survey lives for one crossing.
  static byte[] passage(NoiseBasedChunkGenerator gen, RandomState random, int x, int z) {
    byte[] result = new byte[256];
    if (!((Object) gen instanceof Source source)) return result;
    var settings = gen.generatorSettings().value();
    var slice = settings.noiseSettings().clampToHeightAccessor(LevelHeightAccessor.create(56, 24));
    if (slice.getCellWidth() != 4 || slice.getCellHeight() != 8
        || slice.minY() != 56 || slice.height() != 24) return result;
    var cell = new WaterlineCell(random, x, z, slice, settings, source.terra$waterlineFluids(), 4);
    cell.channel(x, z, result);
    return result;
  }

  private void channel(int x, int z, byte[] result) {
    initializeForFirstCellX();
    try {
      for (int cx = 0; cx < 4; cx++) {
        advanceCellX(cx);
        for (int cz = 0; cz < 4; cz++) {
          int clear = 0xffff;
          for (int y = 79; y >= 62; y--) {
            if ((y & 7) == 7) selectCellYZ((y - 56) >> 3, cz);
            updateForY(y, (y & 7) * .125);
            for (int dx = 0; dx < 4; dx++) {
              updateForX(x + 4 * cx + dx, dx * .25);
              for (int dz = 0; dz < 4; dz++) {
                int bit = 1 << (dx + 4 * dz);
                if (y != 62 && (clear & bit) == 0) continue;
                updateForZ(z + 4 * cz + dz, dz * .25);
                var block = getInterpolatedState();
                if (y > 62) {
                  if (block == null || !block.isAir()) clear &= ~bit;
                } else {
                  int i = 4 * cx + dx + 16 * (4 * cz + dz);
                  if (block == null || block.blocksMotion()) result[i] = RiverPassage.LAND;
                  else if ((clear & bit) != 0 && block.is(net.minecraft.world.level.block.Blocks.WATER))
                    result[i] = RiverPassage.WATER;
                }
              }
            }
          }
        }
        swapSlices();
      }
    } finally {
      stopInterpolation();
    }
  }
}
