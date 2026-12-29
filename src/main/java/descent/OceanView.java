package descent;

import net.minecraft.world.level.Level;

/** The client publishes only the identity of the world where trimming is currently safe. */
public final class OceanView {
  private static volatile Level above;
  private static int cooldown;

  private OceanView() {}

  public static void clear() {
    above = null;
    cooldown = 0;
  }

  // Client thread. A dive takes effect immediately. Wait two dry seconds after surfacing
  // to avoid rebuilding every coastal tile twice per wave while the player is swimming.
  public static void update(Level level, boolean enabled, boolean dry, double cameraY) {
    if (!enabled || level == null || level.dimension() != Level.OVERWORLD || !Depth.hadal(level)) {
      clear();
    } else if (!dry || cameraY < level.getSeaLevel()) {
      above = null;
      cooldown = 40;
    } else if (cooldown > 0) {
      --cooldown;
    } else {
      above = level;
    }
  }

  public static boolean limited(Object level) {
    return level != null && level == above;
  }
}
