package terra;

/** Render-thread state from the active Sodium terrain manager. Never holds a world reference. */
public final class ShaftSight {
  // Keep the old far plane on existing worlds. Extend the opt-in full-depth view on Ascension.
  public static final float FAR = 2560;

  public static float far() {
    var world = net.minecraft.client.Minecraft.getInstance().level;
    return world != null && Depth.ascension(world) ? world.getHeight() + 224 : FAR;
  }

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
