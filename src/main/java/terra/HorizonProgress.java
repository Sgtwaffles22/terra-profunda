package terra;

import java.lang.ref.WeakReference;
import java.util.BitSet;
import java.util.Locale;
import java.util.function.BiPredicate;

/** Client-owned snapshots. Workers never read Minecraft client state or retain tiles. */
public final class HorizonProgress {
  private HorizonProgress() {}

  // A surface preview may arrive through the generator or the render cache. Decisions are
  // latched on the client tick, never made by the workers reporting those arrivals.
  private static final int MAX_PREVIEW_TICKS = 8 * 60 * 20;
  private static final int DETAIL_TICKS = 30 * 20;

  public record View(
      double progress, double forwardX, double forwardZ, int vanillaRadius, boolean previewFirst) {}

  private static volatile Session session;

  public static View view() {
    var s = session;
    return s == null ? null : s.view;
  }

  public static int covered() {
    var s = session;
    return s == null ? 0 : s.observed;
  }

  public static double progress() {
    var v = view();
    return v == null ? 1 : v.progress;
  }

  public static boolean stationary() {
    var s = session;
    return s != null && s.still >= 60 && !s.busy;
  }

  public static boolean owns(Object world) {
    var s = session;
    return world != null && s != null && s.server.refersTo(world);
  }

  /** One outstanding DH admission while Minecraft fills the destination. */
  public static boolean constrained() {
    var s = session;
    return s != null && s.constrained;
  }

  public static boolean arriving() {
    var s = session;
    return s != null && s.recovery > 120;
  }

  /** Native retrieval remains authoritative. Put new work behind local travel. */
  public static boolean defer(int outstanding) {
    var s = session;
    return s != null
        && (s.constrained || s.recovery > 120
            ? outstanding >= 1
            : s.travel > 0 && outstanding >= 2);
  }

  /** After the first burst, interleave near gaps and outer tiles on a settled local camera. */
  public static boolean spreading() {
    var s = session;
    return s != null
        && s.still >= 60
        && !s.busy
        && s.recovery == 0
        && s.total > 0
        && s.observed * 2 >= s.total;
  }

  // Later in the session only a stationary, healthy camera with no outstanding
  // retrieval may borrow the same single surface slot as startup.
  public static boolean canPreview(int pending) {
    return ready() || (pending == 0 && spreading());
  }

  public static int previewRadius() {
    var s = session;
    return s == null ? 0 : s.radius;
  }

  // Borrow only the existing spare slot, after normal startup and recovery.
  public static int edgeRadius() {
    var s = session;
    return s != null
            && s.still >= 60
            && !s.busy
            && s.recovery == 0
            && !s.view.previewFirst
            && s.view.progress >= 1
        ? s.radius
        : 0;
  }

  public static boolean ready() {
    var s = session;
    return s != null && !s.busy && s.recovery == 0 && s.view.progress < 1;
  }

  public static void reset() {
    session = null;
  }

  public static void tick(
      Object world,
      double x,
      double z,
      float yaw,
      double dx,
      double dz,
      int radius,
      int dhRadius,
      boolean busy,
      boolean paused) {
    tick(world, x, z, yaw, dx, dz, radius, dhRadius, busy, paused, false);
  }

  public static void tick(
      Object world,
      double x,
      double z,
      float yaw,
      double dx,
      double dz,
      int radius,
      int dhRadius,
      boolean busy,
      boolean paused,
      boolean constrained) {
    if (world == null) {
      reset();
      return;
    }
    var s = session;
    int cx = (int) Math.floor(x / 16), cz = (int) Math.floor(z / 16);
    int outer = Math.min(dhRadius, Math.max(64, radius + 34));
    if (s == null || !s.server.refersTo(world)) {
      session = s = new Session(world, cx, cz, radius, outer);
    } else if (s.view.previewFirst
        && !paused
        && (s.outer != outer
            || s.view.vanillaRadius != radius
            || Math.max(Math.abs(cx - s.cx), Math.abs(cz - s.cz)) > s.near)) {
      // A teleport needs a new coverage map, never a fresh timeout or a second plan switch.
      Session next = new Session(world, cx, cz, radius, outer);
      next.ticks = s.ticks;
      next.recovery = s.recovery;
      next.travel = s.travel;
      next.client = s.client;
      session = s = next;
    }
    s.radius = dhRadius;
    s.constrained = constrained;
    s.busy = busy || paused || constrained;
    if (paused) return;
    double speed = Math.hypot(dx, dz);
    s.still = speed > .02 ? 0 : Math.min(60, s.still + 1);
    // Only a jump beyond the normal view while adaptive throttling is active.
    // Leave the startup timeout, DH plan, scan range and render distance alone.
    if (busy && speed >= 16. * Math.max(4, radius)) {
      s.recovery = 160;
    } else if (s.recovery > 0) {
      // Once the server has caught up, finish the ramp at double speed.
      int step = !busy && s.recovery <= 120 && s.still >= 40 ? 2 : 1;
      s.recovery = Math.max(0, s.recovery - step);
    }
    if (!busy) s.travel = 0;
    else if (speed >= 1) s.travel = 20;
    else if (s.travel > 0) --s.travel;
    double a = Math.toRadians(yaw);
    double fx = -Math.sin(a), fz = Math.cos(a);
    if (speed > .08 && speed <= 3) {
      fx += 1.5 * dx / speed;
      fz += 1.5 * dz / speed;
      double len = Math.hypot(fx, fz);
      fx /= len;
      fz /= len;
    }
    // Native regeneration limits alone leave first-time high-resolution requests enabled.
    // Keep them on the rough generator until both bands fill. Do not re-enter on pressure.
    boolean preview = s.view.previewFirst && ++s.ticks < MAX_PREVIEW_TICKS && !s.filled();
    if (!preview && !s.view.previewFirst && s.detailTicks < DETAIL_TICKS) ++s.detailTicks;
    double detail = (double) s.detailTicks / DETAIL_TICKS;
    if (s.recovery > 0) detail = Math.min(detail, Math.max(0, 1. - s.recovery / 120.));
    s.view = new View(detail, fx, fz, radius, preview);
  }

  public static void client(Object level) {
    var s = session;
    if (s != null && !s.client.refersTo(level)) s.client = new WeakReference<>(level);
  }

  /**
   * A tile may be seen both at generation and on a later redraw. Mark a chunk only after seeing
   * populated data at its center in the initial band.
   */
  public static void tile(
      Object world,
      boolean completed,
      int x,
      int z,
      int width,
      BiPredicate<Integer, Integer> present) {
    var s = session;
    if (world == null || s == null || width <= 0) return;
    if (completed ? !s.server.refersTo(world) : !s.client.refersTo(world)) return;
    if (completed) s.rate(true, System.nanoTime());
    if (s.observed == s.total) return;
    int left = x - s.cx, top = z - s.cz;
    if (left > s.outer || top > s.outer || left + width <= -s.outer || top + width <= -s.outer)
      return;
    // Redraws within the vanilla square never contribute to either coverage band.
    // Count completed jobs above, but avoid contending with distant coverage reports.
    if (left >= -s.inner
        && top >= -s.inner
        && left <= s.inner + 1 - width
        && top <= s.inner + 1 - width) return;
    s.observe(left, top, width, present);
  }

  public static void waiting(String reason) {
    var s = session;
    if (s != null) {
      s.reason = reason;
      s.when = System.nanoTime();
    }
  }

  public static String stats() {
    var s = session;
    if (s == null) return "";
    long now = System.nanoTime();
    String reason = now - s.when < 1_500_000_000L ? s.reason : s.busy ? "limited" : "ready";
    return String.format(
        Locale.ROOT,
        "DH %.1f jobs/s · near %d%% · horizon %d%% · %s",
        s.rate(false, now),
        s.nearTotal == 0 ? 100 : 100 * s.nearSeen / s.nearTotal,
        s.total == 0 ? 100 : 100 * s.observed / s.total,
        reason);
  }

  private static final class Session {
    final WeakReference<Object> server;
    volatile WeakReference<Object> client = new WeakReference<>(null);
    final int cx, cz, inner, near, outer, nearTotal, total;
    final BitSet seen = new BitSet();
    volatile View view;
    volatile boolean busy, constrained;
    volatile int recovery, travel;
    volatile int still, observed, nearSeen, radius;
    int ticks, detailTicks;
    volatile String reason = "starting";
    volatile long when = System.nanoTime();
    final long since = System.nanoTime();
    final int[] jobs = new int[10];
    long bucket;

    Session(Object world, int cx, int cz, int radius, int reach) {
      this.cx = cx;
      this.cz = cz;
      server = new WeakReference<>(world);
      inner = radius + 2;
      outer = Math.max(inner, reach);
      near = Math.min(outer, Math.max(32, inner + 16));
      nearTotal = 4 * (near - inner) * (near + inner + 1);
      total = 4 * (outer - inner) * (outer + inner + 1);
      view = new View(0, 0, 1, radius, total != 0);
    }

    private int graceStart = -1, changed, previousNear;

    boolean filled() {
      if (observed * 100 < 85 * total || nearSeen * 100 < 70 * nearTotal) return false;
      // Do not switch to costly detail while cheap previews are still closing holes.
      // Give up promptly when DH cannot supply any more near tiles at this resolution.
      if (nearSeen * 100 >= 95 * nearTotal || travel > 0 || recovery > 0) return true;
      if (graceStart < 0) graceStart = ticks;
      if (nearSeen != previousNear) {
        previousNear = nearSeen;
        changed = ticks;
      }
      return ticks - graceStart >= 600 || ticks - changed >= 160;
    }

    synchronized double rate(boolean add, long now) {
      long second = Math.max(bucket, (now - since) / 1_000_000_000L);
      if (second - bucket >= jobs.length) {
        java.util.Arrays.fill(jobs, 0);
        bucket = second;
      }
      while (bucket < second) jobs[(int) (++bucket % jobs.length)] = 0;
      if (add) {
        ++jobs[(int) (bucket % jobs.length)];
        return 0;
      }
      int n = 0;
      for (int count : jobs) n += count;
      return (double) n / Math.min(second + 1, jobs.length);
    }

    synchronized void observe(int left, int top, int width, BiPredicate<Integer, Integer> present) {
      int n = observed, close = nearSeen;
      for (int x = Math.max(-outer, left); x <= Math.min(outer, left + width - 1); ++x) {
        int row = (x + outer) * (2 * outer + 1) + outer;
        int end = row + Math.min(outer, top + width - 1);
        // Redraws often cover a fully observed area. Skip whole runs of
        // completed chunks and the vanilla square, retaining partial holes.
        for (int index = seen.nextClearBit(row + Math.max(-outer, top));
            index <= end;
            index = seen.nextClearBit(index + 1)) {
          int z = index - row;
          int distance = Math.max(Math.abs(x), Math.abs(z));
          if (distance <= inner) {
            index = row + inner;
            continue;
          }
          int sx = (int) (((long) (x - left) * 64 + 32) / width);
          int sz = (int) (((long) (z - top) * 64 + 32) / width);
          if (present.test(sx, sz)) {
            seen.set(index);
            ++n;
            if (distance <= near) ++close;
          }
        }
      }
      nearSeen = close;
      observed = n;
    }
  }
}
