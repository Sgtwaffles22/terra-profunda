package descent;

/** One rotated vault section per world-space density column. Positive density is air. */
final class CavernShape {
  private final double along, cross, radius, taper, halfHeight, bend, pier, reach;
  private final long key;

  CavernShape(long key, double x, double z, double altitude, int size) {
    this.key = key;
    double angle = (key >>> 19 & 255) * Math.PI / 256;
    double cos = Math.cos(angle), sin = Math.sin(angle);
    along = x * cos + z * sin;
    cross = z * cos - x * sin;
    radius = 46 + (key >>> 27 & 15) + 2 * size;
    taper = .56 + .024 * (key >>> 31 & 15);
    halfHeight = (85 + (key >>> 35 & 63) + 12 * size) * altitude;
    bend = 8 * Math.sin(along * .058 + (key >>> 41 & 7));
    pier = Math.hypot(along + radius * .42, cross - bend - 6);
    // Leave an unmodified rim even at the greatest jitter and cave size.
    reach = Relief.smooth((78 - Math.hypot(x, z)) / 16);
  }

  double carve(double original, int dy, double fine, double hall) {
    if (reach == 0 || Math.abs(dy) >= halfHeight * 1.25) return original;
    double h = dy / halfHeight;
    double u = along / radius;
    double v = (cross - bend - 6 * h) / (radius * taper);
    double open = Math.max(original, 1 - u * u - v * v - h * h + .19 * fine + .09 * hall);
    if ((key & (1L << 44)) != 0) open = Math.min(open, (pier - 5 - 9 * h * h - 2 * fine) * .22);
    if ((key >>> 45 & 3) == 0) {
      // A curved stone rib springs from both flanks and thickens near its feet.
      double crown = 10 - 39 * u * u + 3 * hall;
      double rib = Math.max(Math.abs(cross - bend) - 5, Math.abs(dy - crown) - 4 - 3 * u * u);
      open = Math.min(open, rib * .22);
    }
    double weight = reach * Relief.smooth((1.25 - Math.abs(h)) * 4);
    return original + weight * (open - original);
  }
}
