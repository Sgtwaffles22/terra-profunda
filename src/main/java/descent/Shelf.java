package descent;

/** Four-block lattice shared by terrain, structure checks and distant previews. */
final class Shelf {
  private Shelf() {}

  // A second, wider sample catches shoulders that fill the eight-block stencil.
  // Always use raw heights, so a previously filtered chunk cannot affect its neighbor.
  static int blend(int h, int local, int plain, int w, int e, int n, int s,
      int nw, int ne, int sw, int se) {
    if (h >= 0 || h <= plain) return h;
    double fade = Math.min(1., Math.min(-h, h - plain) / 64.);
    double mean = (2. * (w + e + n + s) + nw + ne + sw + se) / 12.;
    double target = local + .24 * fade * (mean - local);
    int rim = Math.max(Math.max(w, e), Math.max(n, s));
    rim = Math.max(rim, Math.max(Math.max(nw, ne), Math.max(sw, se)));
    if (h - rim > 48) target = Math.min(target, rim + 48.);
    // Never lift a narrow peak already clipped by the inner stencil.
    if (local < h - 24) target = Math.min(target, local);
    return Math.clamp((int) Math.round(target), plain, -1);
  }

  static int smooth(int h, int plain, int w, int e, int n, int s, int ww, int ee, int nn, int ss) {
    if (h >= 0 || h <= plain) return h;
    // Symmetric taps leave a planar slope unchanged. Fade the correction at
    // both ends so the shallow shelf and the flat abyssal plain stay fixed.
    double mean = (4. * h + 2. * (w + e + n + s) + ww + ee + nn + ss) / 16.;
    double weight = Math.min(1., Math.min(-h, h - plain) / 48.);
    double target = h + (mean - h) * weight;
    // A pillar has a drop on both sides. A one-sided cliff or a ridge
    // continuous along either axis is not an isolated tower.
    int rim = Math.max(Math.max(ww, ee), Math.max(nn, ss));
    if (h - rim > 24) target = Math.min(target, rim + 24.);
    return Math.clamp((int) Math.round(target), plain, -1);
  }
}
