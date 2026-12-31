package descent;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.Level;

/** No DH classes are linked by vanilla generation or by dedicated servers without DH. */
public final class DistantWork {
  private DistantWork() {}

  // Only DH's scratch region and scratch structure manager implement these markers.
  public interface Region {}

  public interface Structures {}

  public static boolean temporary(net.minecraft.world.level.chunk.ChunkAccess chunk) {
    return chunk instanceof net.minecraft.world.level.chunk.ProtoChunk
        && !(chunk instanceof net.minecraft.world.level.chunk.ImposterProtoChunk)
        && Depth.supported(chunk.getMinBuildHeight());
  }

  public record Budget(int threads, double runtime) {}

  public static Budget budget(int mode, int processors, boolean pressure) {
    int threads =
        switch (mode) {
          case 1 -> 4;
          case 2 -> 5;
          case 3, 4 -> 6;
          default -> throw new IllegalArgumentException("Unknown DH budget");
        };
    double runtime =
        switch (mode) {
          case 1 -> .75;
          case 2 -> .85;
          case 3 -> .90;
          default -> 1.0;
        };
    // Avoid rebuilding worker pools when frame times fluctuate. Adjust duty cycle only.
    return new Budget(Math.min(threads, Math.max(1, processors - 2)), pressure ? .35 : runtime);
  }

  /** Stage just the surface-to-detail pass. DH reads this fraction against its own radius. */
  public static double detailLimit(int radius, double requested, double progress) {
    if (radius <= 0 || requested * radius <= 16 || !(progress < 1)) return requested;
    // Use eight-chunk increments, avoiding config events for tiny changes in coverage.
    double increase = Math.max(0, progress) * (requested * radius - 16);
    return (16 + 8 * Math.floor(increase / 8)) / radius;
  }

  /** Pressure applies immediately. Recover ten percentage points per regular bridge update. */
  public static double adaptiveTime(int mode, Budget base, boolean stationary, double previous) {
    // Only Balanced receives an idle boost. Never boost the 35% pressure budget.
    double target = mode == 2 && stationary && base.runtime() == .85 ? .90 : base.runtime();
    if (previous <= 0 || previous >= target) return target;
    return Math.min(target, (Math.round(previous * 100) + 10) / 100.);
  }

  /** Tick-local hysteresis for the integrated server. Never change worker counts on travel. */
  public static final class TravelPressure {
    private int fast, remaining;

    public void reset() {
      fast = remaining = 0;
    }

    public boolean tick(boolean enabled, boolean paused, boolean stressed, double movementSquared) {
      if (!enabled) {
        reset();
        return false;
      }
      if (paused) return remaining > 0;
      fast = movementSquared >= 1 ? Math.min(6, fast + 1) : 0;
      if (movementSquared >= 256) remaining = 120;
      else if (stressed || movementSquared > 9) remaining = Math.max(80, remaining - 1);
      else if (fast >= 6) remaining = Math.max(30, remaining - 1);
      else if (remaining > 0) --remaining;
      return remaining > 0;
    }
  }

  /** Single integrated server writer. The client never waits for a long tick to finish. */
  public static final class TickPressure {
    private volatile long start, last, eased, spike;
    private int slow;
    private boolean missed;

    // A long in-flight tick is visible to the client before Post fires. Also
    // respond to consecutive budget misses that would evade the 100 ms guard.
    public boolean spike(long now) {
      long t = start, stamp = spike;
      return (t != 0 && now - t >= 75_000_000L)
          || (stamp != 0 && now - stamp >= 0 && now - stamp < 1_500_000_000L);
    }

    // Three consecutive expensive ticks, below the emergency threshold, justify
    // easing detailed generation. A single GC or save spike cannot trigger this.
    public boolean easeDetail(long now) {
      long stamp = eased;
      return stamp != 0 && now - stamp >= 0 && now - stamp < 2_000_000_000L;
    }
    public void begin(long now) { start = now; }
    public void end(long now) {
      long t = start;
      if (t != 0 && now - t >= 100_000_000L) last = now;
      slow = t != 0 && now - t >= 35_000_000L ? Math.min(3, slow + 1) : 0;
      if (slow == 3) eased = now;
      boolean over = t != 0 && now - t >= 50_000_000L;
      if (over && (missed || now - t >= 75_000_000L)) spike = now;
      missed = over;
      start = 0;
    }
    public boolean busy(long now) {
      long t = start, previous = last;
      return (t != 0 && now - t >= 100_000_000L)
          || (previous != 0 && now - previous >= 0 && now - previous < 250_000_000L);
    }
    public void reset() {
      start = last = eased = spike = 0;
      slow = 0;
      missed = false;
    }
  }

  public record Heading(int x, int z) {}

  private static final Heading STILL = new Heading(0, 0);

  private record Target(WeakReference<Level> world, Heading heading, long updated) {}

  private static volatile Target target;

  public static Heading lead(double dx, double dz) {
    double speed = Math.hypot(dx, dz);
    if (!(speed > .08 && speed <= 3)) return STILL;
    double scale = Math.min(48, speed * 100) / speed;
    return new Heading((int) Math.round(dx * scale), (int) Math.round(dz * scale));
  }

  public static void travel(Level world, double dx, double dz) {
    var next = lead(dx, dz);
    if (world == null || next == STILL) {
      target = null;
      return;
    }
    var old = target;
    var ref = old != null && old.world.refersTo(world) ? old.world : new WeakReference<>(world);
    target = new Target(ref, next, System.nanoTime());
  }

  public static Heading heading(Object world) {
    var t = target;
    return t != null
            && world instanceof Level level
            && t.world.refersTo(level)
            && System.nanoTime() - t.updated < 650_000_000L
        ? t.heading
        : STILL;
  }
}
