package descent;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;

/** Continuous bathymetry sampled on the same four-block lattice as the surface climate. */
public final class HadalOcean {
  public static final int FLOOR = Depth.HADAL_TOP + 49;
  private static final int SEA = 63;

  private HadalOcean() {}

  private static double smooth(double value) {
    double t = Math.clamp(value, 0, 1);
    return t * t * (3 - 2 * t);
  }

  // The contour of the continental shelf determines the extent of the basin.
  // Use a separate climate contour for long, narrow trenches within that basin.
  public static int floor(Climate.Sampler climate, int x, int z) {
    var pos = new DensityFunction.SinglePointContext(x, 60, z);
    double ocean = -climate.continentalness().compute(pos);
    if (ocean <= .235) return SEA;
    double shelf = smooth((ocean - .235) / .385);
    double deep = smooth((ocean - .465) / .19);
    double erosion = climate.erosion().compute(pos);
    double axis = climate.weirdness().compute(pos) + .16 * erosion;
    double trench = smooth(1.08 - Math.abs(axis) / .165);
    double basin = 540 + 145 * erosion;
    double depth = 28 + shelf * basin + deep * (90 + trench * (SEA - FLOOR - 118 - basin));
    return Math.max(FLOOR, SEA - (int) Math.round(depth));
  }

  private static int sample(int[] grid, int x, int z) {
    int i = ((z >> 2) + 1) * 7 + (x >> 2) + 1;
    int dx = x & 3, dz = z & 3;
    return Math.floorDiv(
        (grid[i] * (4 - dx) + grid[i + 1] * dx) * (4 - dz)
            + (grid[i + 7] * (4 - dx) + grid[i + 8] * dx) * dz
            + 8,
        16);
  }

  // Check the interpolation lattice before placing rooms or railways in a dry cavern.
  public static boolean overlaps(
      Climate.Sampler climate, int minX, int minZ, int maxX, int maxZ, int roof) {
    if (roof < FLOOR - 6) return false;
    for (int x = (minX - 1) & ~3; x <= maxX + 4; x += 4)
      for (int z = (minZ - 1) & ~3; z <= maxZ + 4; z += 4)
        if (floor(climate, x, z) <= roof + 6) return true;
    return false;
  }

  private static int neighbor(int[] beds, int[] grid, int x, int z) {
    if (x >= 0 && x < 16 && z >= 0 && z < 16) return beds[z * 16 + x];
    return sample(grid, x, z);
  }

  public static void carve(ChunkAccess c, Climate.Sampler climate, Strata source) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    boolean ocean = false;
    for (int i = 0; i < 16; i++)
      if (c.getNoiseBiome((x0 >> 2) + (i & 3), 15, (z0 >> 2) + (i >> 2)).is(BiomeTags.IS_OCEAN)) {
        ocean = true;
        break;
      }
    // Include the dry side of an ocean biome boundary in the wall pass.
    for (int i = 0; i < 4 && !ocean; i++) {
      int qx = x0 >> 2, qz = z0 >> 2;
      ocean =
          source.getNoiseBiome(qx + i, 15, qz - 1, climate).is(BiomeTags.IS_OCEAN)
              || source.getNoiseBiome(qx + i, 15, qz + 4, climate).is(BiomeTags.IS_OCEAN)
              || source.getNoiseBiome(qx - 1, 15, qz + i, climate).is(BiomeTags.IS_OCEAN)
              || source.getNoiseBiome(qx + 4, 15, qz + i, climate).is(BiomeTags.IS_OCEAN);
    }
    if (!ocean) return;
    int[] grid = new int[49];
    for (int i = 0; i < 49; i++)
      grid[i] = floor(climate, x0 + 4 * (i % 7 - 1), z0 + 4 * (i / 7 - 1));
    if (Arrays.stream(grid).min().orElse(SEA) >= 30) return;
    int[] beds = new int[256];
    Arrays.fill(beds, SEA);
    var pos = new BlockPos.MutableBlockPos();
    int lowest = SEA, highest = FLOOR;
    for (int i = 0; i < 256; i++) {
      int x = i & 15, z = i >> 4;
      int y = sample(grid, x, z);
      if (y < 30
          && c.getNoiseBiome((x0 + x) >> 2, 15, (z0 + z) >> 2).is(BiomeTags.IS_OCEAN)
          && c.getFluidState(pos.set(x0 + x, 56, z0 + z)).is(FluidTags.WATER)
          && c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) < 56
          && c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) > y) beds[i] = y;
      lowest = Math.min(lowest, beds[i]);
      highest = Math.max(highest, beds[i]);
    }

    // Large water volumes have only one state. No individual water ticks or
    // neighbor notifications are scheduled for these stable source blocks.
    var water = WATER.defaultBlockState();
    var sections = c.getSections();
    for (int y = lowest & ~15; y <= 48; y += 16) {
      int index = c.getSectionIndex(y);
      var section = sections[index];
      if (y > highest
          && y <= 32
          && section.getClass() == LevelChunkSection.class
          && section.getStates().getClass() == PalettedContainer.class) {
        section =
            new LevelChunkSection(
                new PalettedContainer<>(
                    net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY,
                    water,
                    PalettedContainer.Strategy.SECTION_STATES),
                section.getBiomes());
        sections[index] = section;
      } else {
        for (int i = 0; i < 256; i++) {
          int bed = beds[i];
          if (bed >= y + 15) continue;
          for (int h = Math.max(y, bed + 1); h < Math.min(57, y + 16); h++)
            section.setBlockState(i & 15, h & 15, i >> 4, water, false);
        }
      }
      // Ocean biome cells continue below the old world floor, ending at the seabed.
      if (y < 0) {
        var current = section;
        section.fillBiomesFromNoise(
            (qx, qy, qz, s) -> {
              int x = (qx & 3) * 4 + 2, z = (qz & 3) * 4 + 2;
              return qy * 4 + 2 >= beds[z * 16 + x]
                  ? c.getNoiseBiome(qx, 15, qz)
                  : current.getNoiseBiome(qx & 3, qy & 3, qz & 3);
            },
            climate,
            x0 >> 2,
            y >> 2,
            z0 >> 2);
      }
    }
    var oceanFloor = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    for (int i = 0; i < 256; i++) {
      int x = i & 15, z = i >> 4, bed = beds[i];
      // A halo of climate samples seals steps between columns even across chunk borders.
      int toe =
          Math.min(
              Math.min(neighbor(beds, grid, x + 1, z), neighbor(beds, grid, x - 1, z)),
              Math.min(neighbor(beds, grid, x, z - 1), neighbor(beds, grid, x, z + 1)));
      if (bed == SEA && toe >= 30) continue;
      int top = bed == SEA ? Math.min(30, oceanFloor.getHighestTaken(x, z)) : bed;
      int bottom = Math.min(top, Math.min(toe, bed)) - 6;
      for (int y = top; y >= bottom; y--) {
        var block =
            y == bed
                ? (bed < -900 ? BASALT : bed < -220 ? TUFF : GRAVEL)
                : y < -400 ? DEEPSLATE : STONE;
        c.getSection(c.getSectionIndex(y))
            .setBlockState(x, y & 15, z, block.defaultBlockState(), false);
      }
      if (bed != SEA) {
        int old = oceanFloor.getHighestTaken(x, z);
        if (old > bed && old <= 56) oceanFloor.update(x, old, z, water);
      }
    }
  }
}
