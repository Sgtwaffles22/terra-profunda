package descent.client;

import java.util.random.RandomGenerator;

/** All durations count active client ticks. Never touch the world's random stream. */
final class DiveState {
  static final int CALL_DEPTH = 160;
  private final RandomGenerator random;
  private int waiting, cooldown;
  private float darkness;

  DiveState(RandomGenerator random) {
    this.random = random;
  }

  void reset() {
    waiting = cooldown = 0;
    darkness = 0;
  }

  float darkness() {
    return darkness;
  }

  float fade(double depth, boolean aided, boolean submerged) {
    float target = DiveLight.darkness(depth, aided);
    // Avoid flashes when passing a single overhang, hull or surface-biome edge.
    darkness = submerged ? darkness + Math.clamp(target - darkness, -.05f, .05f) : 0;
    return darkness;
  }

  boolean call(double depth) {
    if (cooldown > 0) --cooldown;
    if (depth < CALL_DEPTH) {
      waiting = 0;
      return false;
    }
    // Crossing the threshold again starts a fresh dwell, never a shorter cooldown.
    if (waiting == 0) waiting = Math.max(cooldown + 1, random.nextInt(12 * 20, 30 * 20 + 1));
    if (--waiting > 0) return false;
    cooldown = random.nextInt(110 * 20, 230 * 20 + 1);
    return true;
  }
}
