package terra;

import static terra.Geology.Field.*;
import static terra.Relief.*;
import static net.minecraft.world.level.block.Blocks.*;

import terra.Ascension.Profile;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Common world-space fields used by surface generation, base heights, the atlas and DH. */
final class LivingPlanet {
  private LivingPlanet() {}

  static double district(long seed, int x, int z, Geology g) {
    int rate = g.get(LANDFORMS);
    if (rate == 0) return 0;
    return smooth((noise(seed + 451, x, z, 894) + rate * .006 - .54) / .33)
        * Math.min(1, g.scale(INTENSITY));
  }

  static double divide(long seed, int x, int z, double y, int limit, Geology g) {
    if (y < 85 || g.get(INTENSITY) == 0) return y;
    double f = district(seed, x, z, g) * smooth((y - 85) / 96.) * smooth((limit - y) / 38.);
    if (f == 0) return y;
    double warp = noise(seed + 744, x, z, 128);
    double line = noise(seed + 743, x, z, 1090) + .12 * warp;
    double spur = smooth(1 - Math.abs(line) / .49);
    double saddle = smooth(1 - Math.abs(noise(seed + 338, x, z, 358)) / .17);
    double ridge = (57 + 27 * warp) * spur - 97 * saddle * spur;
    double mesa = smooth((noise(seed + 454, x, z, 488) - .23) / .32);
    double table = limit * .61 + 12 * noise(seed + 196, x, z, 96);
    double step = mesa * smooth((y - table + 90) / 100.) * (1 - smooth((y - table - 30) / 77.));
    double rift = Math.abs(noise(seed + 557, x, z, 435) + .067 * noise(seed + 559, x, z, 86));
    double canyon =
        46 * smooth(1 - rift / .24) + 46 * smooth(1 - rift / .125) + 55 * smooth(1 - rift / .06);
    double target = y + ridge + (table - y) * step * .9 - canyon;
    return Math.clamp(
        y + Math.min(1.25, f * g.scale(INTENSITY)) * (target - y), Math.min(85, y), limit);
  }

  static Block band(int x, int y, int z) {
    int n = Math.floorMod(y + (int) (4 * Math.sin(x * .026) + 3 * Math.sin(z * .042)), 38);
    return n < 4
        ? RED_TERRACOTTA
        : n < 12
            ? TERRACOTTA
            : n < 16 ? WHITE_TERRACOTTA : n < 29 ? ORANGE_TERRACOTTA : BROWN_TERRACOTTA;
  }

  // The head of the inlet is sea level. Only route an upland course if the
  // entire landward reach clears native rivers and has a solid mainland behind it.
  static int catchment(Climate.Sampler c, RiverBanks rivers, int x, int z, int dx, int dz) {
    for (int u = 136; u <= 264; u += 16)
      for (int v = -16; v <= 16; v += 16) {
        int a = x + dx * u - dz * v, b = z + dz * u + dx * v;
        var at = new DensityFunction.SinglePointContext(a, 63, b);
        if (c.continentalness().compute(at) < -.115
            || c.depth().compute(at) < .008
            || rivers.distance(c, a, b) < 24) return 0;
      }
    return c.temperature().compute(new DensityFunction.SinglePointContext(x, 170, z)) < .17 ? 2 : 1;
  }

  private static boolean weatheredBar(long seed, int u, int v) {
    return noise(seed + 9147, u, v, 13) > -.08;
  }

  static Profile outlet(
      MountainOptions settings,
      int type,
      long seed,
      int u,
      int v,
      Profile nativeLand,
      Geology g,
      int generation) {
    if (u < (generation >= 8 ? 104 : 103) || u > 284 || Math.abs(v) > 84) return null;
    double t = smooth((u - 116) / 118.);
    boolean refined = generation >= 8;
    int section = refined && settings.waterfalls() && u >= 149 && u <= 151 ? 150 : u;
    double bend = section == u ? t : smooth((section - 116) / 118.);
    double axis = v + 14 * Math.sin(section * .021) + 5 * bend * noise(seed, section, 0, 42);
    // The catchment survey clears a corridor 16 blocks either side of the axis.
    // Turn the headwater back toward its center before widening into the lake.
    if (refined && section > 151) {
      double meander = 3.7 * noise(seed + 9144, section, 0, 17);
      double turn = smooth((section - 151) / 42.);
      axis += (v + meander - axis) * turn;
      axis = v + (axis - v) * (1 - smooth((section - 193) / 19.));
    }
    double pool = refined && settings.waterfalls() ? smooth(1 - Math.abs(u - 143) / 6.) : 0;
    double d =
        Math.hypot(axis, Math.max(0, u - (refined ? 224 : 233)))
            - (5 + 5 * smooth((156 - section) / 40.));
    if (generation >= 7) d -= 4 * smooth((147 - u) / 32.);
    if (refined) {
      double reach = smooth((section - 151) / 12.) * smooth((217 - section) / 12.);
      d -= 4.2 * pool + reach * (1.3 + 1.8 * noise(seed + 9140, section, 0, 12));
      // A rounded mouth follows the coast until the stream narrows inland.
      if (u < 131) {
        double outer = Math.abs(axis) - 26;
        d = outer + (d - outer) * smooth((u - 103) / 28.);
      }
    }
    if (refined) {
      double rim = 10 + 1.25 * noise(seed + 9145, u, v, 10);
      d = Math.min(d, Math.hypot(axis, (u - 222) * .78) - rim);
    } else d = Math.min(d, Math.hypot(axis * .93, (u - 228) * .88) - 16);
    boolean erode = generation >= 11 && settings.erosion();
    if (erode && u > 158 && u < 213) {
      double spring = HighlandErosion.feeder(seed, 196 - u, axis, 30, 12);
      double envelope = smooth((u - 158) / 8.) * smooth((213 - u) / 12.);
      d += (Math.min(d, spring) - d) * envelope;
    }
    double influence = 1 - smooth((d - 7) / (refined ? 44. : 32.));
    if (refined) {
      // Ease out before both limits of the local survey, even at corners.
      influence *= smooth((84 - Math.abs(v)) / 16.) * smooth((282 - u) / 34.);
    }
    if (influence <= 0) return null;
    double scale = (settings.peak() - 63) / 437. * (.55 + .45 * g.scale(INTENSITY));
    int fall = settings.waterfalls() ? (int) Math.round(22 * scale) : 0;
    int lift = (int) Math.round(97 * scale) - fall;
    int grade = 62 + Math.clamp(u - 137, 0, 79) * lift / 79 + (u >= 151 ? fall : 0);
    if (refined)
      grade = 62 + RiverCourse.coastalRise(seed, u, lift, fall > 0) + (u >= 151 ? fall : 0);
    int snow = settings.snow();
    if (d < 0) {
      if (grade == 62 && u < 137) {
        int floor = 57;
        if (refined) {
          int channel = 61 - (int) Math.min(6, -d * .56);
          int coast = nativeLand.inlet() ? nativeLand.bed() : 61;
          floor = (int) Math.round(coast + (channel - coast) * smooth((u - 103) / 21.));
        }
        return new Profile(
            floor, 62, 160, snow, snow + 40, true, 0, false, 0, 0, 0, false, UntamedEarth.INLET);
      }
      int lip = u == 150 ? Math.max(0, fall - 1) : 0;
      int bed = grade - 2 - (int) Math.min(5, -d * .35);
      if (refined) {
        double scour = smooth(-d / 4.) * ((erode ? 5.5 : 3.5) * pool + 1.6 * noise(seed + 9141, section, v, 11));
        bed = Math.min(grade - 2, bed - (int) Math.round(scour));
      }
      return new Profile(
          bed,
          grade + lip,
          160,
          snow,
          snow + 40,
          true,
          lip,
          false,
          0,
          0,
          0,
          false,
          UntamedEarth.OUTLET);
    }
    double slope = refined ? .78 + 1.03 * t : 1 + 2.7 * t;
    double edge = grade + 2 + Math.max(0, d) * slope;
    if (generation >= 7 && d > 0) {
      double toe = smooth(d / 5);
      edge += toe * smooth((33 - d) / 19) * (6 + 3 * noise(seed + 9134, u, v, 16));
    }
    if (u < 151) edge += fall * smooth((u - 140) / 10.);
    if (refined) {
      // Shape a shallow bar on one side and a steeper cut bank opposite it.
      double side = Math.clamp(axis / 6., -1, 1) * noise(seed + 9142, section, 0, 26);
      double weather = 4 * noise(seed + 9143, u, v, 11) + side * 9;
      edge += weather * smooth(d / 6) * smooth((33 - d) / 17);
      edge = Math.max(grade + 2, edge);
      if (erode && u > 157 && u < 212) {
        double bar = smooth((side - .05) / .38) * smooth((9 - d) / 6.)
            * smooth((u - 157) / 10.) * smooth((212 - u) / 12.);
        edge += (grade + 1 + .36 * d - edge) * bar;
      }
      if (u < 136) influence *= smooth((u - 103) / 33.);
      // Hold back the bank next to the water, then round into the hillside.
      double outer = smooth((d - 7) / 26.);
      edge += outer * (8 * noise(seed + 9146, u, v, 24) + 6 * side);
    }
    boolean ice = type == 2 && u >= 220 && d > 2 && settings.untamed().glaciers() > 0;
    if (ice) edge += smooth((u - 220) / 35.) * 53 * scale;
    double base = Math.max(64, nativeLand.surface());
    int y = Math.clamp((int) Math.round(base + (edge - base) * influence), 64, settings.peak());
    // Recess the dry rock above the channel. Keep a solid sill at water
    // level, a three-block roof, and an uncut buffer around the waterfall.
    boolean notch =
        generation >= 7
            && settings.caves()
            && !ice
            && d <= 2.6
            && y >= grade + 6
            && u > 159
            && u < 211
            && noise(seed + 9135, u, v, 16) > .04;
    return new Profile(
        y,
        y,
        160,
        snow,
        snow + 40,
        true,
        0,
        false,
        ice ? 12 : 0,
        notch ? grade + 1 : 0,
        notch ? grade + 3 : 0,
        false,
        ice
            ? UntamedEarth.TONGUE
            : refined && d < 3 && y <= grade + 4 && weatheredBar(seed, u, v)
                ? UntamedEarth.BEACH
                : UntamedEarth.CLIFF);
  }
}
