package terra;

import static terra.Relief.*;

import terra.Ascension.Profile;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Routes glacial melt into a second lake. Both banks use the same center and grade. */
final class FrontierWaterways {
  private FrontierWaterways() {}

  static boolean outlet(Climate.Sampler c, RiverBanks rivers, int x, int z, int dx, int dz) {
    for (int u = 60; u <= 156; u += 16)
      for (int v = -24; v <= 24; v += 24) {
        int a = x + u * dx - v * dz, b = z + u * dz + v * dx;
        var ctx = new DensityFunction.SinglePointContext(a, 63, b);
        if (c.depth().compute(ctx) < .005
            || c.continentalness().compute(ctx) < -.055
            || rivers.distance(c, a, b) < 39) return false;
      }
    return true;
  }

  static Profile melt(MountainOptions o, long h, int u, int v, int nativeY, int generation) {
    if (u < 36 || u > 168 || Math.abs(v) > 60) return null;
    // Match the cross section at the lip, then flare the channel below it.
    int section = generation >= 8 && o.waterfalls() && u == 81 ? 80 : u;
    double t = smooth((section - 43) / 35.);
    double cross = v + 10 * Math.sin(section * .026) + 5 * noise(h + 96, section, 0, 24) * t;
    double split = smooth((u - 94) / 25.) * 12;
    double width = 4.2 + 3 * smooth((section - 78) / 16.) - 3 * smooth((section - 90) / 15.);
    double pool = generation >= 8 && o.waterfalls() ? smooth(1 - Math.abs(u - 89) / 8.) : 0;
    width += 3.5 * pool;
    double bank =
        Math.min(
            Math.hypot(Math.abs(cross) - split, Math.max(0, u - 130)) - width,
            Math.hypot(cross * .86, (u - 130) * 1.2) - 19);
    if (bank > 20) return null;
    double scale = (o.peak() - 63) / 437.;
    int lake = 63 + (int) Math.round(142 * scale);
    int drop = o.waterfalls() ? (int) Math.round(18 * scale) : 0;
    int totalDrop = (int) Math.round(39 * scale) - drop;
    int grade = lake - Math.clamp(u - 62, 0, 52) * totalDrop / 52 - (u >= 81 ? drop : 0);
    if (generation >= 8) {
      double tDown =
          drop == 0
              ? RiverCourse.steps(u - 62, 52, 3, .68)
              : u <= 80
                  ? .35 * RiverCourse.steps(u - 62, 18, 1, .85)
                  : .35 + .65 * RiverCourse.steps(u - 81, 33, 2, .85);
      grade = lake - (int) Math.round(tDown * totalDrop) - (u >= 81 ? drop : 0);
    }
    int fall = u == 81 ? Math.max(0, drop - 1) : 0;
    if (bank < 0) {
      int bed = grade - 1 - (int) Math.min(5 + 2 * pool, -bank * (.55 + .32 * pool));
      return new Profile(
          bed,
          grade + fall,
          176,
          o.snow(),
          o.snow() + 56,
          true,
          fall,
          false,
          0,
          0,
          0,
          false,
          u > 96 ? UntamedEarth.DELTA : UntamedEarth.MELT);
    }
    int edge = grade + 1 + (int) Math.round(bank * .7);
    if (u >= 81 && u < 98) edge += (int) Math.round(drop * smooth((98 - u) / 17.));
    int top = (int) Math.round(edge + (Math.max(grade + 1, nativeY) - edge) * smooth(bank / 20.));
    top = Math.min(o.peak(), top);
    return new Profile(
        top,
        top,
        176,
        o.snow(),
        o.snow() + 56,
        true,
        0,
        false,
        0,
        0,
        0,
        false,
        UntamedEarth.SHINGLE);
  }

  // Distributaries share the elevation of the parent stream, including at the confluence.
  static double delta(long seed, int run, double offset, double distance) {
    if (run < 1130 || run > 1460) return distance;
    double f = smooth((run - 1130) / 128.) * smooth((1460 - run) / 62.);
    double side = offset - 6 * f * noise(seed + 991, run, 0, 47);
    double fork = Math.abs(Math.abs(side) - 31 * f) - 4.5 - 2 * f;
    double pool = Math.hypot(offset * .78, (run - 1416) * 1.27) - 41;
    return Math.min(distance, Math.min(fork, pool));
  }
}
