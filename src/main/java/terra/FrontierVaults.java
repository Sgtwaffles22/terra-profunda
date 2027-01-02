package terra;

import static terra.Geology.Field.*;
import static terra.Relief.*;

/** Plan a sunken gallery once per density column, including the halo sampled by adjacent chunks. */
final class FrontierVaults {
  private final double radius, pier, span, gorge, height, ledge, weight, sag;
  private final int level;

  static FrontierVaults at(long seed, int x, int z, Strata s) {
    int i = Math.floorDiv(x, 512), j = Math.floorDiv(z, 512);
    long h = Terrain.hash(seed, i, 3079, j);
    int a = x - (512 * i + 224 + (int) (h & 63)), b = z - (512 * j + 224 + (int) ((h >>> 6) & 63));
    if (Math.abs(a) > 202 || Math.abs(b) > 202 || (h >>> 48) % 150 >= s.options.frequency())
      return null;
    double scale = 1 + .13 * s.options.caves();
    double u = ((h & 65536) == 0 ? a : b) / scale, v = ((h & 65536) == 0 ? b : a) / scale;
    double r = Math.hypot(u / 138, v / 100);
    if (r > 1.14) return null;
    return new FrontierVaults(h, u, v, r, x, z, s);
  }

  private FrontierVaults(long h, double u, double v, double r, int x, int z, Strata s) {
    level = -530 - (int) ((h >>> 12) & 511);
    sag = v * v * .004;
    height = (56 + ((h >>> 22) & 31)) * (.52 + .48 * s.geo.scale(HEIGHT));
    radius = r + .08 * noise(h, x, z, 38);
    weight = smooth((1.11 - r) / .18);
    // A winding lower gorge passes under a transverse causeway with flared abutments.
    gorge = smooth((24 - Math.abs(v - 14 * Math.sin(u * .045))) / 16) * s.geo.scale(VERTICAL);
    span = 1 - Math.abs(u + 6 * Math.sin(v * .063)) / 11;
    pier = Math.hypot(Math.abs(u) - 53, Math.abs(v) - 31);
    ledge = 9 * Math.floor(radius * 5) + 5 * noise(h + 42, x, z, 30);
  }

  double carve(double d, int y, double fine, double hall) {
    double dy = y - level;
    if (dy < -height - 125 || dy > height + 20) return d;
    double floor = -height * .7 + ledge - 51 * gorge;
    double roof = height * (1 - radius * radius) + 6 * fine;
    double inside = Math.min(1 - radius, Math.min(roof - dy, dy - floor) / 36);
    double air = Math.max(d, 1.8 * inside + .09 * fine + .035 * hall);
    double rim =
        smooth((1.04 - radius) / .2) * smooth(Math.min(roof + 12 - dy, dy - floor + 12) / 13.);
    double pillar = (pier - 9 - 13 * Math.pow(Math.min(1, Math.abs(dy) / height), 3)) / 9;
    double arch = Math.max(-span, (Math.abs(dy + 10 + sag) - 4) / 5);
    double rock = Math.min(pillar, arch) + .15 * fine;
    if (rock < 0) air = Math.min(air, air + (rock - air) * rim);
    return d + weight * (air - d);
  }
}
