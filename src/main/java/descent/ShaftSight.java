package descent;

/** Render-thread state from the active Sodium terrain manager. Never holds a world reference. */
public final class ShaftSight {
  // The tallest preset spans 2,352 blocks, plus room for diagonal sight lines.
  public static final float FAR = 2560;
  public static boolean active;
  public static boolean adaptive;
  public static int floor, epoch;

  public static void reset() {
    epoch++;
    adaptive = active = false;
  }

  public static void update(VerticalWindow window) {
    active = window != null && window.fullDepth;
    adaptive = active && window.adaptive;
    if (adaptive) floor = window.detailFloor();
  }

  public static float blend(float pitch) {
    float t = Math.clamp((pitch - 25f) / 30f, 0f, 1f);
    return t * t * (3 - 2 * t);
  }

  public static float extend(float original, float amount, float limit) {
    return original + Math.max(0, limit - original) * amount;
  }

  private ShaftSight() {}
}
