package descent;

import static descent.Geology.Field.*;
import static net.minecraft.world.level.block.Blocks.*;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Shared two-dimensional terrain fields. No chunk reads outside the supplied column. */
public final class Relief {
  private Relief() {}

  public enum Region {
    LIMESTONE,
    GRANITE,
    VOLCANIC,
    SEDIMENTARY,
    CRYSTALLINE,
    FAULT,
    ABYSSAL
  }

  static double noise(long s, int x, int z, int scale) {
    return HadalOcean.noise(s, x, z, scale);
  }

  static double smooth(double t) {
    t = Math.clamp(t, 0, 1);
    return t * t * (3 - 2 * t);
  }

  public static double fault(long seed, int x, int z, Geology g) {
    if (g.get(FAULTS) == 0) return 0;
    double line = noise(seed + 19, x, z, 317) + .14 * noise(seed + 20, x, z, 64);
    return smooth(1 - Math.abs(line) / (.048 * g.scale(FAULTS)));
  }

  public static Region region(long seed, int x, int z, Geology g) {
    if (fault(seed, x, z, g) > .6) return Region.FAULT;
    double n = noise(seed + 914, x, z, 390) * Math.max(.3, g.scale(REGIONS));
    if (n < -.48) return Region.ABYSSAL;
    if (n < -.25) return Region.GRANITE;
    if (n < -.08) return Region.CRYSTALLINE;
    if (n < .14) return Region.SEDIMENTARY;
    if (n < .39) return Region.LIMESTONE;
    return Region.VOLCANIC;
  }

  static double cone(long seed, int x, int z, Geology g) {
    if (g.get(VOLCANISM) == 0) return 0;
    int a = x >> 9, b = z >> 9;
    long h = Terrain.hash(seed, a, 1043, b);
    if ((h >>> 40 & 255) >= 55 * g.scale(VOLCANISM)) return 0;
    double r = Math.hypot((x & 511) - 192 - (h & 127), (z & 511) - 192 - (h >>> 8 & 127));
    return Math.max(0, 1 - r / 116.);
  }

  public static int height(long seed, int x, int z, int base, Geology g) {
    if (!g.enabled || base < 63) return base;
    double wet = smooth((base - 62) / 12.);
    double ridge = 1 - Math.abs(noise(seed + 4, x, z, 270));
    double relief = smooth((ridge - .55) / .45) * smooth((noise(seed + 6, x, z, 471) + .28) * 1.8);
    double pass = smooth((noise(seed + 7, x, z, 84) + .65) * 1.4);
    double detail = noise(seed + 10, x, z, 57) + .26 * noise(seed + 13, x, z, 18);
    if (g.get(DETAIL) > 100) detail += .13 * noise(seed + 93, x, z, 8);
    if (g.get(DETAIL) < 50) detail = noise(seed + 10, x, z, 57);
    double cliff =
        smooth((noise(seed + 22, x, z, 157) - .20) * 4)
            * smooth((97 - base) / 24.)
            * smooth((base - 62) / 4.);
    double uplift =
        relief * (28 + 91 * pass) * g.scale(MOUNTAINS)
            + g.scale(RUGGEDNESS) * (detail * 17 + cliff * 33);
    double f = fault(seed, x, z, g);
    double valley = Math.max(f, smooth(1 - Math.abs(noise(seed + 305, x, z, 204)) / .12));
    double y =
        base
            + wet * uplift
            - wet * valley * g.scale(VALLEYS) * (base - 61 + Math.max(0, uplift) * .87);
    double v = cone(seed, x, z, g);
    if (v > 0)
      y += smooth(v * 5) * Math.max(0, base + wet * (v * 131 - 49 * smooth((v - .85) / .15)) - y);
    return Math.clamp((int) Math.round(y), 63, 301);
  }

  // Keep structures in their original terrain. Feather the change over a margin inside the
  // reference area.
  static int blend(int before, int after, int x, int z, List<BoundingBox> boxes) {
    double weight = 1;
    for (var b : boxes) {
      int d = Math.max(Math.max(b.minX() - x, x - b.maxX()), Math.max(b.minZ() - z, z - b.maxZ()));
      weight = Math.min(weight, smooth((d - 3) / 18.));
    }
    return before + (int) Math.round((after - before) * weight);
  }

  static void land(ChunkAccess c, long seed, Strata source, StructureManager structures) {
    var g = source.geo;
    if (!g.enabled) return;
    List<BoundingBox> boxes = new ArrayList<>();
    if (c.hasAnyStructureReferences() && structures.shouldGenerateStructures())
      for (var start : structures.startsForStructure(c.getPos(), s -> true))
        if (start.getBoundingBox().maxY() > -64) boxes.add(start.getBoundingBox());
    var pos = new BlockPos.MutableBlockPos();
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        int wx = x0 + x, wz = z0 + z;
        int base = c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
        if (base < 56 || base > 301) continue;
        var biome = c.getNoiseBiome(wx >> 2, 15, wz >> 2);
        if (biome.is(BiomeTags.IS_OCEAN)) continue;
        double f = fault(seed, wx, wz, g);
        boolean river =
            biome.is(BiomeTags.IS_RIVER) && source.options.rivers() && g.get(RIVERS) > 0;
        boolean sink = f > .89 && noise(seed + 71, wx, wz, 127) > .32 && (base > 64 || river);
        int y = blend(base, height(seed, wx, wz, base, g), wx, wz, boxes);
        if (sink && blend(base, -180, wx, wz, boxes) > -180) sink = false;
        if (sink) {
          // Narrow bridges span the chasm at intervals. River sinks carry surface water down.
          boolean bridge = Math.abs(noise(seed + 84, wx, wz, 75)) < .052 && !river;
          for (int h = base - (bridge ? 5 : 0); h >= -180; h--) {
            pos.set(wx, h, wz);
            if (!c.getBlockState(pos).hasBlockEntity())
              c.setBlockState(
                  pos, river ? WATER.defaultBlockState() : AIR.defaultBlockState(), false);
          }
          continue;
        }
        if (y == base) continue;
        Block cap = c.getBlockState(pos.set(wx, base, wz)).getBlock();
        if (!cap.defaultBlockState().isSolid()
            || cap == BEDROCK
            || c.getBlockState(pos).hasBlockEntity()) continue;
        double cone = cone(seed, wx, wz, g);
        if (y > base) {
          for (int h = base + 1; h <= y; h++) {
            Block rock =
                cone > .45
                    ? (cone > .945 && h >= y - 2 ? MAGMA_BLOCK : BASALT)
                    : h == y
                        ? (y > 200 ? SNOW_BLOCK : cap)
                        : h >= y - 2 && cap == GRASS_BLOCK ? DIRT : STONE;
            c.setBlockState(pos.set(wx, h, wz), rock.defaultBlockState(), false);
          }
          if (cone > .75 && y > base + 32) {
            int roof = base + 14 + (int) (32 * (cone - .75));
            for (int h = base + 4; h <= roof; h++)
              c.setBlockState(
                  pos.set(wx, h, wz), (h < base + 8 ? LAVA : AIR).defaultBlockState(), false);
          }
        } else {
          for (int h = base; h > y; h--)
            if (!c.getBlockState(pos.set(wx, h, wz)).hasBlockEntity())
              c.setBlockState(pos, AIR.defaultBlockState(), false);
          for (int h = y; h >= y - 4; h--)
            c.setBlockState(pos.set(wx, h, wz), (h == y ? cap : STONE).defaultBlockState(), false);
        }
      }
  }

  /**
   * DH rough heights are first-air coordinates. Only sample the surface, never generate a deep
   * column.
   */
  public static int distant(
      Strata source, Climate.Sampler climate, long seed, int x, int z, int firstAir) {
    if (!source.geo.enabled) return firstAir;
    if (firstAir >= 64) return height(seed, x, z, firstAir - 1, source.geo) + 1;
    if (firstAir > 56 || !source.getNoiseBiome(x >> 2, 15, z >> 2, climate).is(BiomeTags.IS_OCEAN))
      return firstAir;
    int floor = HadalOcean.seabed(climate, x, z, source);
    int bed = Math.min(firstAir - 1, Math.max(-34, floor));
    if (source.options.islands()) bed = Math.max(bed, Marine.peak(climate, x, z, source));
    return bed + 1;
  }
}
