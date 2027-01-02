package terra;

import static terra.Geology.Field.*;
import static terra.Relief.*;

/** Generation 7 erosion fields. Sample only world coordinates, never neighboring chunks. */
final class SculptedEarth {
  private SculptedEarth() {}

  // Weathering follows two sides of a divide. Secondary ridges split off obliquely.
  // Cap the displacement smoothly near the summit and leave the waterline intact.
  static double ridge(
      long seed, int x, int z, int u, double cross, double y, int peak, double rough, Geology geo) {
    if (y <= 88 || y >= peak || rough == 0) return y;
    double strength =
        Math.min(1.35, rough)
            * Math.min(1.3, geo.scale(INTENSITY))
            * smooth((y - 88) / 83)
            * smooth((peak - y) / 42)
            * Math.min(1, geo.scale(LANDFORMS));
    if (strength == 0) return y;
    double bend = noise(seed + 9041, x, z, 146), joint = noise(seed + 9042, x, z, 42);
    double side = cross / Math.hypot(65, cross);
    double fork = (u + .46 * Math.abs(cross) + 53 * bend + 11 * joint) / 174.;
    double branch = Math.abs(fork - Math.rint(fork)) * 2;
    double rib = smooth(1 - branch / .64);
    double incision = smooth((branch - .64) / .36);
    double divide = 1 - smooth(Math.abs(cross) / 122);
    double lee = .5 + .5 * side;
    double spur = (23 + 12 * bend) * rib - (10 + 10 * lee) * incision;
    double fine = noise(seed + 9043, x, z, 14);
    double ravine = smooth(1 - Math.abs(joint + .18 * fine) / .21);
    double ledge = smooth((fine + .09) / .18) - .5;
    double delta =
        12 * bend
            + (1 - divide) * spur
            + divide * (19 - 15 * branch)
            + 7 * side * joint
            + 3.4 * ledge
            - (4 + 7 * lee) * ravine;
    return Math.clamp(y + strength * delta, 80, peak);
  }

  // Lower the outer shoulders gradually. The original survey is a hard upper
  // bound, including in tight bends where a neighboring river is closer.
  static double valley(long seed, int x, int z, double y, double distance) {
    if (distance <= 16 || distance >= 136 || y <= 67) return y;
    double t = smooth((distance - 16) / 41) * smooth((136 - distance) / 62);
    double chute =
        smooth(
            1 - Math.abs(noise(seed + 9051, x, z, 67) + .15 * noise(seed + 9052, x, z, 19)) / .32);
    return y - t * Math.min((y - 64) * .28, 8 + 24 * chute);
  }

  // Terraces are convex combinations of monotone ramps. Both ends map exactly
  // to themselves, leaving the planar deep ocean and trench floors untouched.
  static double ledges(double t, double weather, double strata) {
    if (t <= 0 || t >= 1) return t;
    double bench = .38 + .1 * strata;
    double breaks =
        .34 * smooth(t / (bench - .09))
            + .38 * smooth((t - bench) / .27)
            + .28 * smooth((t - .75) / .25);
    return t + (.35 + .18 * weather) * (breaks - t);
  }

  static double wall(long seed, int x, int z, double t) {
    if (t <= 0 || t >= 1) return t;
    return ledges(t, noise(seed + 9062, x, z, 36), noise(seed + 9063, x, z, 123));
  }

  static int keel(long seed, int x, int z, int thickness) {
    double depth = smooth((thickness - 4) / 13.);
    if (depth == 0) return 0;
    return (int)
        Math.round(
            depth * (6 + 3 * noise(seed + 9064, x, z, 10) + 1.5 * noise(seed + 9065, x, z, 4)));
  }

  // Broad folds shared by exposed cliff faces and the deep cave strata.
  static int fold(long seed, int x, int z) {
    return (int) Math.round(11 * noise(seed + 9070, x, z, 180) + 3 * noise(seed + 9071, x, z, 43));
  }
}
