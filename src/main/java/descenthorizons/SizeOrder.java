package descenthorizons;

import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import it.unimi.dsi.fastutil.Swapper;
import it.unimi.dsi.fastutil.ints.IntComparator;

/** Decorate each sorting slot once. Keep DH's exact quicksort swaps, including ties. */
public final class SizeOrder implements IntComparator, Swapper {
  private static final ThreadLocal<SizeOrder> WORK = ThreadLocal.withInitial(SizeOrder::new);
  private final int[] keys = new int[1024];

  // Geometry can repeat even when lighting, colors and model choices differ.
  // Retain only the exact size/index vector and its resulting permutation.
  // Bound memory to 64 small layouts per worker. Large inputs use scratch only.
  private static final class Layout {
    final int[] before, after;
    int count;

    Layout(int n) {
      before = new int[n];
      after = new int[n];
    }
  }
  private final Layout[] layouts = new Layout[64];

  private SizeOrder() {}

  public static boolean sort(RenderDataPointReducingList list, int count) {
    if (count < 24 || count > 1024) return false;
    var scratch = WORK.get();
    var keys = scratch.keys;
    for (int i = 0; i < count; ++i) {
      int node = list.getSortingIndex(i);
      int size = list.getSize(node);
      if (size < 0 || size > 32767) return false;
      keys[i] = size << 16 | node;
    }
    if (count <= 512) {
      int hash = keys[0] * 31 + keys[count >> 1] * 17 + keys[count - 1] + count;
      int index = ((hash ^ (hash >>> 16)) * 0x9e3779b9) >>> 26;
      var saved = scratch.layouts[index];
      if (saved != null && saved.count == count
          && java.util.Arrays.equals(keys, 0, count, saved.before, 0, count)) {
        for (int i = 0; i < count; ++i) list.setSortingIndex(i, saved.after[i] & 65535);
        return true;
      }
      if (saved == null || saved.before.length < count)
        scratch.layouts[index] = saved = new Layout(Integer.highestOneBit(count - 1) << 1);
      saved.count = 0;
      System.arraycopy(keys, 0, saved.before, 0, count);
      it.unimi.dsi.fastutil.Arrays.quickSort(0, count, scratch, scratch);
      System.arraycopy(keys, 0, saved.after, 0, count);
      saved.count = count;
    } else {
      it.unimi.dsi.fastutil.Arrays.quickSort(0, count, scratch, scratch);
    }
    for (int i = 0; i < count; ++i) list.setSortingIndex(i, keys[i] & 65535);
    return true;
  }

  @Override
  public int compare(int a, int b) {
    return Integer.compare(keys[a] >>> 16, keys[b] >>> 16);
  }

  @Override
  public void swap(int a, int b) {
    int k = keys[a];
    keys[a] = keys[b];
    keys[b] = k;
  }
}
