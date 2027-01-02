package terra.client;

import terra.internal.terracore.Curves;

/** Attenuate the ambient part of the finished lightmap, preserving luminous blocks. */
public final class DiveLight {
  private static float strength;
  private static final float[] FALL_OFF = new float[16];

  static {
    for (int i = 0; i < 16; ++i) FALL_OFF[i] = 1 - smooth(i / 12f);
  }

  private DiveLight() {}

  static float smooth(float x) {
    return Curves.smooth(x);
  }

  // Ease light out early enough to notice on the shelf, retaining some blue at twilight.
  static float darkness(double depth, boolean aided) {
    float twilight = smooth((float) ((depth - 24) / 104));
    float abyss = smooth((float) ((depth - 80) / 144));
    return (.58f * twilight + .42f * abyss) * (aided ? .25f : 1);
  }

  static float range(float far, float darkness) {
    return far - Math.max(0, far - 18) * darkness;
  }

  public static void setStrength(float value) {
    strength = Math.clamp(value, 0, 1);
  }

  public static int pixel(int block, int abgr) {
    if (strength == 0 || block >= 12) return abgr;
    float dark = strength * FALL_OFF[block];
    int r = Math.round((abgr & 255) * (1 - .975f * dark));
    int g = Math.round(((abgr >>> 8) & 255) * (1 - .955f * dark));
    int b = Math.round(((abgr >>> 16) & 255) * (1 - .92f * dark));
    return (abgr & 0xff000000) | (b << 16) | (g << 8) | r;
  }
}
