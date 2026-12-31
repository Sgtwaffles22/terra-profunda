package descenthorizons;

import java.lang.ref.WeakReference;
import java.util.Arrays;

/** The worker keeps only primitive arrays and weak identities, never a level or a chunk. */
public final class Fields {
  private static final ThreadLocal<Fields> LOCAL = ThreadLocal.withInitial(Fields::new);
  private WeakReference<Object> sampler = new WeakReference<>(null);
  private WeakReference<Object> strata = new WeakReference<>(null);
  public final Grid bed = new Grid();
  // Filter taps must never sample previously filtered nodes, even after cache eviction.
  public final Grid rawBed = new Grid();

  public static Fields forSampler(Object owner) {
    var f = LOCAL.get();
    if (!f.sampler.refersTo(owner)) {
      f.sampler = new WeakReference<>(owner);
      f.bed.clear();
      f.rawBed.clear();
    }
    return f;
  }

  public Grid forSource(Object source) {
    if (!strata.refersTo(source)) {
      strata = new WeakReference<>(source);
      bed.clear();
      rawBed.clear();
    }
    return bed;
  }

  public static final class Grid {
    public static final int MISS = Integer.MIN_VALUE;
    private static final int SIZE = 4096;
    private final long[] keys = new long[SIZE];
    private final int[] values = new int[SIZE];

    private Grid() {
      clear();
    }

    private void clear() {
      Arrays.fill(values, MISS);
    }

    private static long key(int x, int z) {
      return ((long) x << 32) | (z & 0xffffffffL);
    }

    private static int slot(int x, int z) {
      // Ocean chunks read overlapping 7 x 7 grids spaced four blocks apart.
      // Modulo 4096, the first six multiples of 1765 and of its inverse are
      // all at least 550 slots from zero. This keeps a 7 x 550 strip resident
      // in either traversal direction. Always check the full key on a wrap.
      return ((x >> 2) + 1765 * (z >> 2)) & (SIZE - 1);
    }

    public int get(int x, int z) {
      int i = slot(x, z);
      return keys[i] == key(x, z) ? values[i] : MISS;
    }

    public void put(int x, int z, int value) {
      int i = slot(x, z);
      keys[i] = key(x, z);
      values[i] = value;
    }
  }
}
