package descent;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import org.joml.Vector3dc;

/** One per Sodium renderer, owned by its render thread. Never retains chunks or mesh data. */
public final class VerticalWindow {
  public interface Ocean {
    int revision();

    boolean hidden(int x, int z);

    default int keepFrom() {
      return OceanMask.KEEP_FROM;
    }
  }

  // Sodium uses a cylindrical horizontal range. Keep a two-chunk guard
  // beyond the requested circle for occlusion graph traversal and motion.
  private int circle;

  public void undergroundRange(int horizontal) {
    int range = Math.clamp(horizontal, 2, 32) + 2;
    circle = range * range;
    changed = true;
  }

  private Ocean ocean;
  private int revision;
  private boolean surface;

  public void ocean(Ocean ocean) {
    this.ocean = ocean;
    surface = false;
    changed = true;
  }

  public interface Sections {
    void onSectionAdded(int x, int y, int z);

    void onSectionRemoved(int x, int y, int z);
  }

  private static final class Column {
    final int x, z;
    int lo, hi, target; // resident half-open interval, initially empty
    Column next;

    Column(int x, int z) {
      this.x = x;
      this.z = z;
    }

    int move(int bottom, int top, Sections out) {
      int cost = 0;
      for (int y = lo; y < Math.min(hi, bottom); y++) {
        out.onSectionRemoved(x, y, z);
        cost++;
      }
      for (int y = Math.max(lo, top); y < hi; y++) {
        out.onSectionRemoved(x, y, z);
        cost++;
      }
      for (int y = bottom; y < Math.min(top, lo); y++) {
        out.onSectionAdded(x, y, z);
        cost++;
      }
      for (int y = Math.max(bottom, hi); y < top; y++) {
        out.onSectionAdded(x, y, z);
        cost++;
      }
      lo = bottom;
      hi = top;
      return cost;
    }
  }

  private final int min, max, radius, budget, shaft;
  public final boolean fullDepth;
  public final boolean adaptive;

  public int detailFloor() {
    return bottom * 16;
  }

  private final Long2ObjectOpenHashMap<Column> ready = new Long2ObjectOpenHashMap<>();
  private final Column[] rings = new Column[65];
  private int lastMotion, lastX, lastZ, bottom, top, ring = rings.length;
  private boolean changed;

  public VerticalWindow(int min, int max, int radius, int budget) {
    this(min, max, radius, budget, 0);
  }

  public VerticalWindow(int min, int max, int radius, int budget, int shaft) {
    this(min, max, radius, budget, shaft, false, false);
  }

  VerticalWindow(
      int min, int max, int radius, int budget, int shaft, boolean fullDepth, boolean adaptive) {
    this.fullDepth = fullDepth;
    this.adaptive = fullDepth && adaptive;
    if (shaft < 0) throw new IllegalArgumentException();
    this.shaft = fullDepth ? 0 : shaft;
    if (min >= max || radius < 1 || budget < 1) throw new IllegalArgumentException();
    this.min = min;
    this.max = max;
    this.radius = radius;
    this.budget = budget;
  }

  public void add(int x, int z) {
    long key = ChunkPos.asLong(x, z);
    if (ready.containsKey(key)) return;
    ready.put(key, new Column(x, z));
    changed = true;
  }

  public void remove(int x, int z, Sections out) {
    Column c = ready.remove(ChunkPos.asLong(x, z));
    if (c == null) return;
    // Drain synchronously. The next frame rebuilds its work list from ready columns only.
    for (int y = c.lo; y < c.hi; y++) out.onSectionRemoved(x, y, z);
    changed = true;
  }

  public void frame(Vector3dc camera, Sections out) {
    frame(camera, out, 0);
  }

  public void frame(Vector3dc camera, Sections out, int motion) {
    int x = SectionPos.posToSectionCoord(camera.x()), z = SectionPos.posToSectionCoord(camera.z());
    int center = Math.clamp(SectionPos.posToSectionCoord(camera.y()), min, max - 1);
    // Bound the depth of Sodium's connected visibility graph. Align the transition
    // to four-section bands so moving a few blocks does not rebuild distant walls.
    int
        low =
            adaptive
                ? Math.max(min, (center & ~3) - 12)
                : fullDepth ? min : Math.max(min, center - radius),
        high = Math.min(max, center + radius + 1);
    int shaftLow = adaptive ? min : Math.max(min, low - shaft - (motion < 0 ? 2 : 0));
    int shaftHigh = Math.min(max, high + (motion > 0 ? 2 : 0));
    boolean underground = circle > 0 && center < -4;
    boolean crossing = x != lastX || z != lastZ;
    if (ocean != null) {
      boolean above = OceanMask.above(camera.y(), true);
      int v = ocean.revision();
      if (surface != above || above && revision != v) changed = true;
      surface = above;
      revision = v;
    }
    if (changed
        || lastMotion != motion
        || bottom != low
        || top != high
        || ((underground || adaptive || motion != 0 || shaft > 0 || ring < rings.length)
            && (x != lastX || z != lastZ))) {
      changed = false;
      lastMotion = motion;
      bottom = low;
      top = high;
      lastX = x;
      lastZ = z;
      java.util.Arrays.fill(rings, null);
      ring = rings.length;
      for (Column c : ready.values()) {
        c.next = null;

        int d = Math.min(rings.length - 1, Math.max(Math.abs(c.x - x), Math.abs(c.z - z)));
        int dx = c.x - x, dz = c.z - z;
        c.target = d <= 1 ? shaftLow : low;
        if (underground && (long) dx * dx + (long) dz * dz > circle) c.target = high;
        if (surface && c.target < ocean.keepFrom() && ocean.hidden(c.x, c.z))
          c.target = ocean.keepFrom();
        if (c.lo == c.target && c.hi == (d <= 1 ? shaftHigh : high)) continue;
        c.next = rings[d];
        rings[d] = c;
        ring = Math.min(ring, d);
      }
    }
    // Always finish a column. Process the camera's 3x3 neighborhood immediately.
    int remaining = motion == 0 && !(underground && crossing) ? budget : Math.max(1, budget / 2);
    while (ring < rings.length) {
      Column c = rings[ring];
      if (c == null) {
        ring++;
        continue;
      }
      if (remaining <= 0 && ring > 1) break;
      rings[ring] = c.next;
      c.next = null;
      remaining -= c.move(c.target, ring <= 1 ? shaftHigh : top, out);
    }
  }
}
