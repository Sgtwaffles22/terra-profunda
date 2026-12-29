package descenthorizons;

import java.lang.ref.WeakReference;
import java.util.Arrays;

/** The worker keeps only primitive arrays and weak identities, never a level or a chunk. */
public final class Fields {
  private static final ThreadLocal<Fields> LOCAL = ThreadLocal.withInitial(Fields::new);
  private WeakReference<Object> sampler = new WeakReference<>(null);
  private WeakReference<Object> strata = new WeakReference<>(null);
  public final Grid bed = new Grid(4096);

  public static Fields forSampler(Object owner) {
    var f = LOCAL.get();
    if (!f.sampler.refersTo(owner)) {
      f.sampler = new WeakReference<>(owner);
      f.bed.clear();
    }
    return f;
  }

  public Grid forSource(Object source) {
    if (!strata.refersTo(source)) {
      strata = new WeakReference<>(source);
      bed.clear();
    }
    return bed;
  }

  public static final class Grid {
    public static final int MISS = Integer.MIN_VALUE;
    private final long[] keys;
    private final int[] values;

    private Grid(int size) {
      keys = new long[size];
      values = new int[size];
      clear();
    }

    private void clear() {
      Arrays.fill(values, MISS);
    }

    private static long key(int x, int z) {
      return ((long) x << 32) | (z & 0xffffffffL);
    }

    private int slot(int x, int z) {
      int h = x * 0x9e3779b9 ^ z * 0x85ebca6b;
      return (h ^ (h >>> 16)) & (keys.length - 1);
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
