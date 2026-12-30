package descent;

import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** All shapes use world coordinates. Only the current chunk is written. */
final class Marine {
  static final int HIGHEST_BED = -55;
  static final int SAND_DEPTH = 3;

  private Marine() {}

  // Apply the cap after flooded passages and vents so a mouth stays open and
  // gravity blocks always have a solid footing. Never raise the floor.
  static void sand(ChunkAccess c, int[] beds, boolean preview) {
    for (int i = 0; i < 256; i++) {
      int bed = beds[i], x = i & 15, z = i >> 4;
      if (bed >= HadalOcean.SEA) continue;
      int depth = 0;
      for (; depth <= SAND_DEPTH; depth++) {
        int y = bed - depth;
        var block = c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z).getBlock();
        if (block != STONE && block != DEEPSLATE && block != TUFF) break;
      }
      if (depth > SAND_DEPTH) {
        for (int y = bed; y > bed - SAND_DEPTH; y--) write(c, x, y, z, SAND, preview);
      }
    }
  }

  static void decorate(
      ChunkAccess c, Climate.Sampler climate, Strata source, int[] beds, int[] footings, boolean preview) {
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
      if (bed > HIGHEST_BED) continue;
      int dx = wx - cx, dz = wz - cz;
      if (center < -110
          && center >= source.seaFloor() + (source.flatOceans ? 37 : 32)
          && Math.abs(dx) <= 32
          && Math.abs(dz) <= 19) {
        double d = dx * dx / 784. + dz * dz / 225.;
        int mid = center - (source.flatOceans ? 20 : 15);
        if (d < 1.38) {
          int half = (int) (10 * Math.sqrt(Math.max(0, 1 - d)));
          boolean mouth = !source.flatOceans && (Math.abs(dx) - 17) * (Math.abs(dx) - 17) + dz * dz <= 30;
          boolean rim = (Math.abs(dx) - 17) * (Math.abs(dx) - 17) + dz * dz <= 72;
          int stop = Math.min(source.flatOceans ? footings[i] - 6 : bed, mid + (rim ? 35 : half + 5));
          if (source.flatOceans && mid + half + 3 > stop) continue;
          int roof = mouth ? mid + 35 : mid + half;
          for (int y = mid - half - 5; y <= stop; y++) {
            boolean inside = d < 1 && y >= mid - half && y <= roof;
            write(c, x, y, z, inside ? WATER : y < mid ? DEEPSLATE : TUFF, preview);
          }
          if (mouth && stop == bed) map.update(x, bed, z, WATER.defaultBlockState());
          continue;
        }
      }
      // An eroded stone span above the seabed, with two piers and an open channel.
      int a = dx, b = dz + 28;
      if (!source.flatOceans && center < -110 && Math.abs(a) <= 18 && Math.abs(b) <= 3 && Math.abs(center - bed) < 56) {
        int top = center + 18 - a * a / 23 - Math.abs(b);
        int bottom = Math.abs(a) > 13 ? bed + 1 : top - 3 - a * a / 45;
        for (int y = Math.max(bottom, bed + 1); y <= top; y++) write(c, x, y, z, TUFF, preview);
        if (top > bed) map.update(x, top, z, TUFF.defaultBlockState());
        continue;
      }
      long h = Terrain.hash(salt, wx, 878, wz);
      if (source.geo.enabled && bed < -120 && bed > source.seaFloor() + 54) {
        // Flooded lateral passages run the length of a shelf. Mouths reach the seabed at intervals.
        int lane = (int) Math.round(63 + 15 * Math.sin(wx * .034 + (salt & 255)));
        int side = Math.abs((wz & 127) - lane);

        if (side < 11) {
          int laneBed = HadalOcean.seabed(climate, wx, wz - (wz & 127) + lane, source);
          int mid = laneBed - 23;
          if (Math.abs(bed - laneBed) < 30 && mid - 13 > source.seaFloor() && (source.flatOceans ? mid + 17 < footings[i] : mid + 10 < bed)) {
            boolean opening = !source.flatOceans && (wx & 127) < 9 && side < 5;
            for (int n = -12; n <= (opening ? bed - mid : 12); n++)
              write(
                  c,
                  x,
                  mid + n,
                  z,
                  side < 8 && (Math.abs(n) < 8 || opening && n > 0) ? WATER : DEEPSLATE,
                  preview);
            // The passage floor can cross an empty cavern. Tie both flanks back
            // into the six-block lining under the ocean, leaving the centre open.
            // Stop at the lining so the original sediment and water depth survive.
            if (side >= 8) {
              for (int y = mid + 13; y < bed - 6; y++) {
                if (c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z).isAir())
                  write(c, x, y, z, DEEPSLATE, preview);
              }
            }
            // Across steep slopes the two side walls may end at different heights.
            // Bridge short air gaps to the rock immediately below the five-block
            // floor. Keep existing solid blocks (including ores) and fluids intact.
            for (int y = mid - 13; y >= mid - 16 && y > source.seaFloor(); y--) {
              if (!c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z).isAir()) break;
              write(c, x, y, z, DEEPSLATE, preview);
            }
            if (opening) map.update(x, bed, z, WATER.defaultBlockState());
          }
        }
      }
      // Keep vent fields flush on flat floors. No elevated chimney or arch fragments.
      if (source.flatOceans) {
        if (bed < -180 && (h & 63) == 0 && source.geo.enabled
            && source.geo.get(Geology.Field.VOLCANISM) > 0
            && HadalOcean.noise(salt + 321, wx, wz, 83) > .49)
          write(c, x, bed, z, MAGMA_BLOCK, preview);
        continue;
      }
      // Both chimney masks require the low six bits to be clear. Avoid sampling
      // volcanic noise where neither placement rule can succeed.
      if (bed >= -180 || (h & 63) != 0) continue;
      boolean field =
          source.geo.enabled
              && source.geo.get(Geology.Field.VOLCANISM) > 0
              && HadalOcean.noise(salt + 321, wx, wz, 83) > .49;
      if (field || (h & 1023) == 0) {
        int chimney = 2 + (int) ((h >>> 11) & 3);
        for (int n = 1; n < chimney; n++) write(c, x, bed + n, z, BASALT, preview);
        write(c, x, bed + chimney, z, MAGMA_BLOCK, preview);
        map.update(x, bed + chimney, z, MAGMA_BLOCK.defaultBlockState());
        var bubbles = BUBBLE_COLUMN.defaultBlockState().setValue(BubbleColumnBlock.DRAG_DOWN, true);
        for (int n = 1; n <= 12; n++) {
          int y = bed + chimney + n;
          var section = c.getSection(c.getSectionIndex(y));
          if (!section.getBlockState(x, y & 15, z).is(WATER)) break;
          if (!preview) Support.record(c, x, y, z, bubbles);
          section.setBlockState(x, y & 15, z, bubbles, false);
        }
      }
    }
  }

  private static void write(ChunkAccess c, int x, int y, int z, Block block, boolean preview) {
    var section = c.getSection(c.getSectionIndex(y));
    if (!section.getBlockState(x, y & 15, z).hasBlockEntity()) {
      if (!preview) Support.record(c, x, y, z, block.defaultBlockState());
      section.setBlockState(x, y & 15, z, block.defaultBlockState(), false);
    }
  }
}
