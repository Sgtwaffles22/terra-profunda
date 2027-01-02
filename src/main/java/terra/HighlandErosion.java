package terra;

import static terra.Relief.noise;
import static terra.Relief.smooth;

/** Generation 11. All distances are in the range's local frame, independent of chunk order. */
final class HighlandErosion {
  private HighlandErosion() {}

  static double shape(long seed, int u, int v, double across, double y, int peak, double power) {
    if (power <= 0 || y <= 68 || y >= peak) return y;
    double weight = smooth((y - 68) / 62) * smooth((peak - y) / 54);
    // Broad spurs continue through the divide. Tributaries fork higher up the slope,
    // merging into a wider, shallower draw toward the valley bottom.
    double spur = noise(seed + 4801, u, v, 264);
    double downhill = Math.abs(across);
    double lane = u + 83 * spur + 18 * noise(seed + 4802, u, v, 79);
    double spacing = 184 + (seed & 31);
    double offset = lane - spacing * Math.rint(lane / spacing);
    double foot = 1 - smooth((y - 105) / 208);
    double width = 26 + 15 * foot;
    double fork = 52 * (1 - smooth((downhill - 152) / 460));
    double main = smooth(1 - Math.abs(offset) / width);
    double branch = smooth(1 - Math.abs(Math.abs(offset) - fork) / (width * .74));
    double cut = Math.max(main, .62 * branch);
    double gullies = smooth(downhill / 124) * cut * (1 - .58 * foot);
    double swell = 13 * spur + (4 + 5 * foot) * noise(seed + 4803, u, v, 109);
    return y + weight * power * (swell - 15 * gullies);
  }

  /** A blind spring on a side slope. Use the receiving stream's grade all the way to the fork. */
  static double feeder(long seed, int run, double offset, int length, double reach) {
    double along = Math.clamp(run, 0, length);
    double across = (seed & 1) == 0 ? offset : -offset;
    double t = smooth(along / length);
    double bend = Math.sin(2 * Math.PI * along / length) * reach * .13;
    double thread = Math.hypot(across - reach * (1 - t) - bend, run - along) - 1.8 - t;
    return Math.min(thread, Math.hypot(across - reach, run) - reach * .14 - 1.4);
  }
}
