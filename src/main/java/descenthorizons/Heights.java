package descenthorizons;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLongArray;

/** Four slots per bucket. Workers share exact results, never interpolated heights. */
public final class Heights {
  public static final int MISS = Integer.MIN_VALUE;
  private static final int MASK = (1 << 17) - 1;
  private static final int WAYS = 4;
  private final AtomicLongArray cells = new AtomicLongArray((MASK + 1) * WAYS);

  // The lock is only taken at finder construction, never on the sampling path.
  private record Owner(
      WeakReference<Object> state, int min, int max, boolean caveless, Heights table) {}

  private static final WeakHashMap<Object, Owner> ACTIVE = new WeakHashMap<>();

  public static synchronized Heights shared(
      Object level, Object state, int min, int max, boolean caveless) {
    var current = ACTIVE.get(level);
    if (current != null
        && current.state.refersTo(state)
        && current.min == min
        && current.max == max
        && current.caveless == caveless) return current.table;
    var table = new Heights();
    ACTIVE.put(level, new Owner(new WeakReference<>(state), min, max, caveless, table));
    return table;
  }

  private static boolean valid(int x, int z) {
    return x >= -30000000 && x <= 30000000 && z >= -30000000 && z <= 30000000;
  }

  // Each coordinate needs 26 signed bits. Biased Y uses 12, with zero reserved for empty.
  private static long key(int x, int z) {
    return ((long) x << 38) | ((z & 0x3ffffffL) << 12);
  }

  private static int slot(int x, int z) {
    int h = (x * 0x9e3779b9) ^ (z * 0x85ebca6b);
    return (h ^ (h >>> 16)) & MASK;
  }

  public int get(int x, int z) {
    if (!valid(x, z)) return MISS;
    long expected = key(x, z);
    int base = slot(x, z) * WAYS;
    for (int i = base; i < base + WAYS; i++) {
      long cell = cells.get(i);
      if (cell == 0L) break;
      if ((cell & ~4095L) == expected) return (int) (cell & 4095) - 2048;
    }
    return MISS;
  }

  public void put(int x, int z, int height) {
    if (!valid(x, z) || height <= -2048 || height >= 2048) return;
    long key = key(x, z);
    long entry = key | (height + 2048);
    int base = slot(x, z) * WAYS;
    for (int i = base; i < base + WAYS; i++) {
      long cell = cells.get(i);
      if (cell == 0L && cells.compareAndSet(i, 0L, entry)) return;
      if (cell != 0L && (cell & ~4095L) == key) {
        cells.set(i, entry);
        return;
      }
    }
    // Use mixed high bits so aligned LOD grids do not always replace slot zero.
    int victim = (x * 0x7feb352d + z * 0x846ca68b) >>> 30;
    cells.set(base + victim, entry);
  }
}
