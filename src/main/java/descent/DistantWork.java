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
