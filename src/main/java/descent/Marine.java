package descent;

import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.tags.*;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** All shapes use world coordinates. Only the current chunk is written. */
final class Marine {
  private Marine() {}

  static Block sediment(int x, int z, int y, int toe, long seed) {
    if (y - toe > 4) return y < -400 ? DEEPSLATE : STONE;
    long patch = Terrain.hash(seed, x >> 3, y >> 4, z >> 3);
    int h = y + (int) (patch & 31);
    if (h > 28) return SAND;
    if (h > -120) return (patch & 64) == 0 ? CLAY : GRAVEL;
    if (h > -480) return (patch & 64) == 0 ? TUFF : ANDESITE;
    if (h > -1000) return (patch & 64) == 0 ? DEEPSLATE : TUFF;
    return (patch & 64) == 0 ? BASALT : BLACKSTONE;
  }

  // One possible cone per 640-block cell. The outer apron is part of the
  // seabed lattice, so a peak never needs a kilometer of extra block writes.
  private static double radius(Climate.Sampler climate, int x, int z, Strata source) {
    int u = Math.floorDiv(x, 640), v = Math.floorDiv(z, 640);
    long k = Terrain.hash(Strata.climateSalt(climate), u, 817, v);
    int a = u * 640 + 192 + (int) (k & 255), b = v * 640 + 192 + (int) ((k >>> 8) & 255);
    int dx = x - a, dz = z - b;
    if (source.geo.enabled) {
      int rate = source.geo.get(Geology.Field.ISLANDS);
      if ((k >>> 26 & 65535) * 100 >= rate * 65536) return 200;
      int delta = (k & 65536) == 0 ? 1 : -1;
      if (Math.abs(dx) > 194 || Math.abs(dz) > 165) return 200;
      if (HadalOcean.offshore(climate, a, b) < 448) return 200;
      double r = Math.hypot(dx, dz) * (1 + .065 * Math.sin(dx * .09) + .05 * Math.cos(dz * .12));
      if ((k >>> 42 & 127) < rate * .64)
        r = Math.min(r, Math.hypot(dx - 103, dz - 56 * delta) * 1.47);
      if (rate > 100 && (k >>> 49 & 127) < (rate - 100) * 1.28)
        r = Math.min(r, Math.hypot(dx + 115, dz + 54 * delta) * 1.68);
      return r;
    }
    if (Math.abs(dx) > 132 || Math.abs(dz) > 132 || HadalOcean.offshore(climate, a, b) < 448)
      return 200;
    return Math.sqrt(dx * dx + dz * dz)
        * (1 + .065 * Math.sin(dx * .09) + .05 * Math.cos(dz * .12));
  }

  static int raise(Climate.Sampler climate, int x, int z, int floor, Strata source) {
    double r = radius(climate, x, z, source);
    if (r >= 118) return floor;
    double f = Math.clamp((118 - r) / 51, 0, 1);
    return (int) Math.round(floor + (42 - floor) * f * f * (3 - 2 * f));
  }

  static boolean cone(Climate.Sampler climate, int x, int z, Strata source) {
    return radius(climate, x, z, source) < 100;
  }

  static int peak(Climate.Sampler climate, int x, int z, Strata source) {
    double r = radius(climate, x, z, source);
    return r > 62 ? -2048 : (int) Math.round(113 - r * 1.16 - 25 * Math.max(0, 1 - r / 10));
  }

  static void island(ChunkAccess c, Climate.Sampler climate, Strata source) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    if (!cone(climate, x0 + 8, z0 + 8, source)) return;
    var map = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    var surface = c.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        double r = radius(climate, x0 + x, z0 + z, source);
        if (r > 62 || !c.getNoiseBiome((x0 + x) >> 2, 15, (z0 + z) >> 2).is(BiomeTags.IS_OCEAN))
          continue;
        int old = map.getHighestTaken(x, z);
        if (old > 56 || old < -100) continue;
        int height = (int) Math.round(113 - r * 1.16 - 25 * Math.max(0, 1 - r / 10));
        for (int y = old + 1; y <= height; y++) {
          Block rock = r < 6 && y >= 87 ? MAGMA_BLOCK : y > 86 || (y & 7) < 2 ? BASALT : BLACKSTONE;
          write(c, x, y, z, rock);
        }
        if (height > old) {
          var state = c.getSection(c.getSectionIndex(height)).getBlockState(x, height & 15, z);
          map.update(x, height, z, state);
          surface.update(x, height, z, state);
        }
      }
  }

  static void decorate(ChunkAccess c, Climate.Sampler climate, Strata source, int[] beds) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    long salt = Strata.climateSalt(climate);
    var map = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    // Chambers stay within one 128-block planning cell. Their side walls
    // continue into a solid shell even where the bed drops off rapidly.
    long key = Terrain.hash(salt, x0 >> 7, 839, z0 >> 7);
    int cx = (x0 & ~127) + 48 + (int) (key & 31), cz = (z0 & ~127) + 48 + (int) ((key >>> 5) & 31);
    boolean near = Math.abs(cx - x0 - 8) <= 40 && Math.abs(cz - z0 - 8) <= 40;
    int center = near ? HadalOcean.seabed(climate, cx, cz, source) : 63;
    for (int i = 0; i < 256; i++) {
      int bed = beds[i], x = i & 15, z = i >> 4, wx = x + x0, wz = z + z0;
      if (bed > -55) continue;
      int dx = wx - cx, dz = wz - cz;
      if (center < -110
          && center >= source.seaFloor() + 32
          && Math.abs(dx) <= 32
          && Math.abs(dz) <= 19) {
        double d = dx * dx / 784. + dz * dz / 225.;
        int mid = center - 15;
        if (d < 1.38) {
          int half = (int) (10 * Math.sqrt(Math.max(0, 1 - d)));
          boolean mouth = (Math.abs(dx) - 17) * (Math.abs(dx) - 17) + dz * dz <= 30;
          boolean rim = (Math.abs(dx) - 17) * (Math.abs(dx) - 17) + dz * dz <= 72;
          int stop = Math.min(bed, mid + (rim ? 35 : half + 5));
          int roof = mouth ? mid + 35 : mid + half;
          for (int y = mid - half - 5; y <= stop; y++) {
            boolean inside = d < 1 && y >= mid - half && y <= roof;
            write(c, x, y, z, inside ? WATER : y < mid ? DEEPSLATE : TUFF);
          }
          if (mouth && stop == bed) map.update(x, bed, z, WATER.defaultBlockState());
          continue;
        }
      }
      // An eroded stone span above the seabed, with two piers and an open channel.
      int a = dx, b = dz + 28;
      if (center < -110 && Math.abs(a) <= 18 && Math.abs(b) <= 3 && Math.abs(center - bed) < 56) {
        int top = center + 18 - a * a / 23 - Math.abs(b);
        int bottom = Math.abs(a) > 13 ? bed + 1 : top - 3 - a * a / 45;
        for (int y = Math.max(bottom, bed + 1); y <= top; y++) write(c, x, y, z, TUFF);
        if (top > bed) map.update(x, top, z, TUFF.defaultBlockState());
        continue;
      }
      long h = Terrain.hash(salt, wx, 878, wz);
      if (source.geo.enabled && bed < -120 && bed > source.seaFloor() + 54) {
        // Flooded lateral passages run the length of a shelf. Mouths reach the seabed at intervals.
        int lane = (int) Math.round(63 + 15 * Math.sin(wx * .034 + (salt & 255)));
        int side = Math.abs((wz & 127) - lane);

        if (side < 11
            && Math.abs(bed - HadalOcean.seabed(climate, wx, wz - (wz & 127) + lane, source))
                < 30) {
          int mid = HadalOcean.seabed(climate, wx, wz - (wz & 127) + lane, source) - 23;
          if (mid - 13 > source.seaFloor() && mid + 10 < bed) {
            boolean opening = (wx & 127) < 9 && side < 5;
            for (int n = -12; n <= (opening ? bed - mid : 12); n++)
              write(
                  c,
                  x,
                  mid + n,
                  z,
                  side < 8 && (Math.abs(n) < 8 || opening && n > 0) ? WATER : DEEPSLATE);
            if (opening) map.update(x, bed, z, WATER.defaultBlockState());
          }
        }
      }
      boolean field =
          source.geo.enabled
              && source.geo.get(Geology.Field.VOLCANISM) > 0
              && HadalOcean.noise(salt + 321, wx, wz, 83) > .49;
      if (bed < -180 && (h & (field ? 63 : 1023)) == 0) {
        int chimney = 2 + (int) ((h >>> 11) & 3);
        for (int n = 1; n < chimney; n++) write(c, x, bed + n, z, BASALT);
        write(c, x, bed + chimney, z, MAGMA_BLOCK);
        map.update(x, bed + chimney, z, MAGMA_BLOCK.defaultBlockState());
        var bubbles = BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, true);
        for (int n = 1; n <= 12; n++) {
          int y = bed + chimney + n;
          var section = c.getSection(c.getSectionIndex(y));
          if (!section.getBlockState(x, y & 15, z).is(WATER)) break;
          section.setBlockState(x, y & 15, z, bubbles, false);
        }
      }
    }
  }

  private static void write(ChunkAccess c, int x, int y, int z, Block block) {
    var section = c.getSection(c.getSectionIndex(y));
    if (!section.getBlockState(x, y & 15, z).hasBlockEntity())
      section.setBlockState(x, y & 15, z, block.defaultBlockState(), false);
  }
}
