package descent;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.*;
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

  static double noise(long seed, int x, int z, int scale) {
    int u = Math.floorDiv(x, scale), v = Math.floorDiv(z, scale);
    double dx = smooth(Math.floorMod(x, scale) / (double) scale);
    double dz = smooth(Math.floorMod(z, scale) / (double) scale);
    double value = 0;
    for (int i = 0; i < 2; i++)
      for (int j = 0; j < 2; j++)
        value +=
            (Terrain.hash(seed, u + i, scale, v + j) >>> 11)
                * 0x1.0p-53
                * (i == 0 ? 1 - dx : dx)
                * (j == 0 ? 1 - dz : dz);
    return 2 * value - 1;
  }

  public static double offshore(Climate.Sampler climate, int x, int z) {
    return Coastline.distance(climate, x, z);
  }

  // SEA is a sentinel: leave the vanilla column intact along the coast.
  public static int floor(Climate.Sampler climate, int x, int z) {
    return ((x | z) & 3) == 0 ? Coastline.bed(climate, x, z) : computeFloor(climate, x, z);
  }

  static int computeFloor(Climate.Sampler climate, int x, int z) {
    return computeFloor(climate, x, z, Geology.LEGACY);
  }

  static int computeFloor(Climate.Sampler climate, int x, int z, Geology g) {
    double distance = offshore(climate, x, z);
    if (distance <= 100) return SEA;
    long seed = Strata.climateSalt(climate);
    double detail = noise(seed, x, z, 36);
    double ridge = noise(seed, x, z, 104);
    double width = distance < 384 ? Coastline.width(climate, x, z) : 1;
    double start = 166 + 32 * width + 10 * ridge + 4 * detail;
    if (g.enabled) start = 100 + (start - 100) * (.5 + .5 * g.scale(Geology.Field.SHELF));
    double shelf = 20 + 35 * smooth((distance - 100) / (start - 100)) + 4 * detail;
    if (distance <= start) return 62 - (int) Math.round(shelf);
    // Alternating steep faces and shelves, with smaller incisions across the slope.
    double slope = (distance - start) / (104 + 20 * width);
    double drop =
        .37 * smooth(slope / .33)
            + .35 * smooth((slope - .38) / .29)
            + .28 * smooth((slope - .72) / .28);
    double ravine = smooth(1 - Math.abs(ridge + .13 * detail) / .14);
    double mount = smooth((noise(seed + 1, x, z, 128) - .45) / .45);
    double basin =
        Math.clamp(1090 + 240 * noise(seed + 2, x, z, 224) + 72 * detail + 175 * ravine, 800, 1400);
    basin -= mount * (420 + 100 * detail);
    // Long, branching crests on the open seabed. Gate the narrow trench
    // axes separately, so a broad ocean never flattens into a single pit.
    double chain = noise(seed + 3, x, z, 440) + .13 * ridge;
    double crest = smooth(1 - Math.abs(chain) / .19);
    double range = smooth((distance - 336) / 112.) * crest;
    basin -= range * (610 + 180 * noise(seed + 4, x, z, 96));
    basin = Math.max(basin, 95 + 40 * detail);
    double fault = Math.abs(noise(seed + 5, x, z, 380) + .08 * ridge);
    double trench = smooth((distance - 448) / 80.) * smooth((.16 - fault) / .11);
    if (g.enabled) {
      double t = g.scale(Geology.Field.TRENCHES);
      trench = t == 0 ? 0 : smooth((distance - 448) / 80.) * smooth((.16 * t - fault) / (.11 * t));
      // Long spreading ridges, a terraced platform and scattered seamounts.
      double spread = smooth((distance - 309) / 129.);
      double mesa = smooth((noise(seed + 326, x, z, 210) - .21) * 6);
      double spine = smooth(1 - Math.abs(chain + .31) / .11);
      double vent = smooth((noise(seed + 321, x, z, 83) - .48) * 3.4);
      double pit = smooth((noise(seed + 325, x, z, 37) - .66) * 5);
      basin =
          Math.clamp(
              basin
                  + spread
                      * (240 * pit
                          - 400 * spine
                          - 380 * mesa
                          - 485 * vent * g.scale(Geology.Field.VOLCANISM)),
              100,
              1660);
    }
    double depth = shelf + (basin - shelf) * drop;
    depth += trench * (62 - FLOOR - depth);
    return Math.max(FLOOR, 62 - (int) Math.round(depth));
  }

  private static int interpolate(int a, int b, int c, int d, int dx, int dz) {
    return Math.floorDiv((a * (4 - dx) + b * dx) * (4 - dz) + (c * (4 - dx) + d * dx) * dz + 8, 16);
  }

  private static int sample(int[] grid, int x, int z) {
    int i = ((z >> 2) + 1) * 7 + (x >> 2) + 1;
    return interpolate(grid[i], grid[i + 1], grid[i + 7], grid[i + 8], x & 3, z & 3);
  }

  /** Match the actual carved column, even between grid nodes on steep trench walls. */
  public static int seabed(Climate.Sampler climate, int x, int z) {
    return seabed(climate, x, z, null);
  }

  static int node(Climate.Sampler climate, int x, int z, Strata source) {
    if (source == null || !source.modern) return floor(climate, x, z);
    if (source.options.depth() == 0) return SEA;
    var depths = descenthorizons.Fields.forSampler(climate).forSource(source);
    int bed = depths.get(x, z);
    if (bed != descenthorizons.Fields.Grid.MISS) return bed;
    bed = shape(climate, x, z, source);
    depths.put(x, z, bed);
    return bed;
  }

  private static int shape(Climate.Sampler climate, int x, int z, Strata source) {
    int h = source.geo.enabled ? Coastline.rock(climate, x, z, source.geo) : floor(climate, x, z);
    if (h >= 0) return h;
    // Cut narrow winding canyons across the continental slope, leaving shallow shores alone.
    long salt = Strata.climateSalt(climate);
    double canyon = smooth(1 - Math.abs(noise(salt + 39, x, z, 155)) / .085);
    h = Math.max(FLOOR, h - (int) Math.round(140 * canyon * smooth(-h / 180.)));
    h = (int) Math.round(h * (source.seaFloor() / (double) FLOOR));
    return h;
  }

  public static int seabed(Climate.Sampler climate, int x, int z, Strata source) {
    int u = x & ~3, v = z & ~3;
    return interpolate(
        node(climate, u, v, source),
        node(climate, u + 4, v, source),
        node(climate, u, v + 4, source),
        node(climate, u + 4, v + 4, source),
        x & 3,
        z & 3);
  }

  // Check the interpolation lattice before placing rooms or railways in a dry cavern.
  public static boolean overlaps(
      Climate.Sampler climate, int minX, int minZ, int maxX, int maxZ, int roof) {
    return overlaps(climate, minX, minZ, maxX, maxZ, roof, null);
  }

  public static boolean overlaps(
      Climate.Sampler climate, int minX, int minZ, int maxX, int maxZ, int roof, Strata source) {
    if (roof < (source == null ? FLOOR : source.seaFloor()) - 6) return false;
    for (int x = (minX - 1) & ~3; x <= maxX + 4; x += 4)
      for (int z = (minZ - 1) & ~3; z <= maxZ + 4; z += 4)
        if (node(climate, x, z, source) <= roof + 6) return true;
    return false;
  }

  private static int neighbor(int[] beds, int[] grid, int x, int z) {
    if (x >= 0 && x < 16 && z >= 0 && z < 16) return beds[z * 16 + x];
    return sample(grid, x, z);
  }

  private static final ThreadLocal<int[]> GRID = ThreadLocal.withInitial(() -> new int[49]),
      BEDS = ThreadLocal.withInitial(() -> new int[256]);

  public static void carve(ChunkAccess c, Climate.Sampler climate, Strata source) {
    carve(c, climate, source, false);
  }

  public static void preview(ChunkAccess c, Climate.Sampler climate, Strata source) {
    if (!DistantWork.temporary(c)) throw new IllegalArgumentException("Expected a scratch chunk");
    carve(c, climate, source, true);
  }

  private static void carve(
      ChunkAccess c, Climate.Sampler climate, Strata source, boolean preview) {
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
    int[] grid = GRID.get();
    boolean submerged = false;
    for (int i = 0; i < 49; i++) {
      grid[i] = node(climate, x0 + 4 * (i % 7 - 1), z0 + 4 * (i / 7 - 1), source);
      submerged |= grid[i] < SEA;
    }
    if (!submerged) return;
    int[] beds = BEDS.get();
    Arrays.fill(beds, SEA);
    var pos = new BlockPos.MutableBlockPos();
    int lowest = SEA, highest = FLOOR;
    // Do not leave an uncut pillar where the original seabed happens to reach
    // Y 56. Check for open ocean at the waterline and leave that layer intact.
    int waterline = SEA - 1;
    for (int i = 0; i < 256; i++) {
      int x = i & 15, z = i >> 4;
      int y = sample(grid, x, z);
      if (y < SEA
          && c.getNoiseBiome((x0 + x) >> 2, 15, (z0 + z) >> 2).is(BiomeTags.IS_OCEAN)
          && c.getFluidState(pos.set(x0 + x, waterline, z0 + z)).is(FluidTags.WATER)
          && c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) < waterline
          && c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) > y) beds[i] = y;
      lowest = Math.min(lowest, beds[i]);
      highest = Math.max(highest, beds[i]);
    }

    if (!preview) Support.ocean(c, beds, waterline);
    // Large water volumes have only one state. No individual water ticks or
    // neighbor notifications are scheduled for these stable source blocks.
    var water = WATER.defaultBlockState();
    var sections = c.getSections();
    for (int y = (preview ? Math.max(0, lowest) : lowest) & ~15; y <= 48; y += 16) {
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
          for (int h = Math.max(y, bed + 1); h < Math.min(waterline, y + 16); h++)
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
      if (bed == SEA && toe >= SEA) continue;
      int top = bed == SEA ? Math.min(49, oceanFloor.getHighestTaken(x, z)) : bed;
      if (bed == SEA && toe >= top) continue;
      int bottom = Math.min(top, Math.min(toe, bed)) - 6;
      if (preview) bottom = Math.max(0, bottom);
      for (int y = top; y >= bottom; y--) {
        var block =
            y == bed
                ? source.modern
                    ? Marine.sediment(x0 + x, z0 + z, bed, toe, Strata.climateSalt(climate))
                    : (bed < -900 ? BASALT : bed < -220 ? TUFF : GRAVEL)
                : y < -400 ? DEEPSLATE : STONE;
        if (!preview) Support.record(c, x, y, z, block.defaultBlockState());
        c.getSection(c.getSectionIndex(y))
            .setBlockState(x, y & 15, z, block.defaultBlockState(), false);
      }
      if (bed != SEA) {
        int old = oceanFloor.getHighestTaken(x, z);
        if (old > bed && old < waterline) oceanFloor.update(x, old, z, water);
      }
    }
    if (!preview && source.modern) Marine.decorate(c, climate, source, beds);
  }
}
