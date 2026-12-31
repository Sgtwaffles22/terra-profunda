package descenthorizons;

import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import java.util.Arrays;
import java.util.function.LongPredicate;

/**
 * Bounded, worker-local reuse of DH's completed vertical reductions. Retain only primitive
 * snapshots. Input is already shaded, lit, filtered and projected for the current camera.
 */
public final class ColumnReuse implements LongPredicate {
  private static final ThreadLocal<ColumnReuse> WORK = ThreadLocal.withInitial(ColumnReuse::new);
  private static final int SLOTS = 512;
  private final Entry[] entries = new Entry[SLOTS];
  private LongPredicate model;
  private Entry writing;
  private int models;

  private static final class Entry {
    long[] data = new long[64];
    final long[] flags = new long[4];
    int count, limit;
  }

  public static ColumnReuse worker() {
    return WORK.get();
  }

  /** Only simple, distinct input and output slices used by DH's multi-point reducer. */
  public boolean accepts(ColumnRenderView in, ColumnRenderView out) {
    return writing == null && in.size >= 12 && in.size <= 256 && out.size >= 2
        && out.size < in.size && out.size <= 64 && out.size == out.maxVerticalSliceCount
        && in.size == in.maxVerticalSliceCount && in.data != out.data
        && in.dataOffset >= 0 && in.dataOffset <= in.data.size() - in.size
        && out.dataOffset >= 0 && out.dataOffset <= out.data.size() - out.size;
  }

  // The hash only selects a candidate. Verify every packed value, including light and alpha,
  // and all model classifications consumed by populate before copying even one result.
  public boolean reuse(ColumnRenderView in, ColumnRenderView out, LongPredicate test) {
    var values = in.data.elements();
    int offset = in.dataOffset, n = in.size;
    long key = values[offset] * 31 + values[offset + n / 2] * 17 + values[offset + n - 1];
    key = (key ^ (key >>> 29) ^ n) * 0x9e3779b97f4a7c15L;
    int slot = (int) (key >>> 55);
    var entry = entries[slot];
    if (entry == null) entries[slot] = entry = new Entry();
    if (entry.count == n && entry.limit == out.size
        && Arrays.equals(values, offset, offset + n, entry.data, 0, n)
        && sameModels(entry, test)) {
      System.arraycopy(entry.data, n, out.data.elements(), out.dataOffset, out.size);
      return true;
    }
    entry.count = 0;
    if (entry.data.length < n + out.size) entry.data = new long[n + out.size];
    System.arraycopy(values, offset, entry.data, 0, n);
    model = test;
    models = 0;
    writing = entry;
    return false;
  }

  private boolean sameModels(Entry entry, LongPredicate test) {
    int j = 0;
    for (int i = 0; i < entry.count; ++i) {
      long v = entry.data[i];
      if (!RenderDataPointReducingList.isDataVisible(v)
          || RenderDataPointUtil.getYMin(v) >= RenderDataPointUtil.getYMax(v)) continue;
      if (test.test(v) != ((entry.flags[j >>> 6] & (1L << j)) != 0)) return false;
      ++j;
    }
    return true;
  }

  @Override
  public boolean test(long v) {
    boolean flag = model.test(v);
    long mask = 1L << models;
    int word = models++ >>> 6;
    if (flag) writing.flags[word] |= mask;
    else writing.flags[word] &= ~mask;
    return flag;
  }

  public void finish(ColumnRenderView in, ColumnRenderView out) {
    System.arraycopy(out.data.elements(), out.dataOffset, writing.data, in.size, out.size);
    writing.limit = out.size;
    writing.count = in.size;
  }

  public void clear() {
    model = null;
    writing = null;
  }
}
