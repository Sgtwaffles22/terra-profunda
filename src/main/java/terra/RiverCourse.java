package terra;

import static terra.Relief.*;

/** Longitudinal river profiles. A whole cross section shares one water level. */
final class RiverCourse {
  private RiverCourse() {}

  // Ease each reach into a pool at either end. The linear component prevents
  // an overly wide shelf at low grades. Endpoints are exact, even at a lip.
  static double steps(int distance, int length, int reaches, double easing) {
    if (distance <= 0) return 0;
    if (distance >= length) return 1;
    double u = distance * (double) reaches / length;
    int reach = (int) u;
    double t = u - reach;
    return (reach + t + easing * (smooth(t) - t)) / reaches;
  }

  static int coastalRise(long seed, int u, int lift, boolean falls) {
    int runs = 3 + (int) ((seed >>> 22) % 3);
    // The last source above the fall and the falling column share a grade.
    // The foot flattens into a plunge pool before the short estuary.
    if (!falls) return (int) Math.round(lift * steps(u - 137, 79, runs + 1, .64));
    double first = .093;
    double t =
        u <= 150
            ? first * steps(u - 137, 13, 1, .94)
            : first + (1 - first) * steps(u - 151, 65, runs, .89);
    return (int) Math.round(lift * t);
  }

  static int alpineDrop(long seed, int a, int totalDrop) {
    int runs = 3 + (int) ((seed >>> 33) % 3);
    // Retain the original elevations on both sides of the two spillways.
    int first = 113 * totalDrop / 493, second = 366 * totalDrop / 493;
    if (a <= 648) return (int) Math.round(first * steps(a - 535, 113, 2, .77));
    if (a <= 901)
      return first + (int) Math.round((second - first) * steps(a - 649, 252, runs, .82));
    return second + (int) Math.round((totalDrop - second) * steps(a - 902, 126, 2, .78));
  }
}
