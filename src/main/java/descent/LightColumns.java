package descent;

import it.unimi.dsi.fastutil.longs.*;
import it.unimi.dsi.fastutil.objects.ObjectCollection;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.DataLayer;

/**
 * Each light engine has one writer. Readers get a frozen index via vanilla's volatile publication.
 */
public final class LightColumns {
  public interface Source {
    void descent$changes(LongSet changes);
  }

  public static final boolean ENABLED =
      Boolean.parseBoolean(System.getProperty("descent.lightSnapshots", "true"));

  // Keep a light layer outside each end of the taller preset.
  private static final int MIN = (Depth.BEYOND >> 4) - 1, HEIGHT = 21 - MIN;

  private static final class Column {
    final Object owner;
    final DataLayer[] values;
    int count;

    Column(Object owner, Column old) {
      this.owner = owner;
      values = old == null ? new DataLayer[HEIGHT] : old.values.clone();
      count = old == null ? 0 : old.count;
    }
  }

  private Long2ObjectOpenHashMap<Column> previous;
  private int previousSize;

  public Long2ObjectOpenHashMap<DataLayer> publish(
      Long2ObjectOpenHashMap<DataLayer> live, LongSet changes) {
    boolean initial = previous == null;
    var columns = initial ? new Long2ObjectOpenHashMap<Column>() : previous.clone();
    // A token, never the snapshot itself, so shared columns cannot retain old indexes.
    Object owner = new Object();
    int entries = initial ? 0 : previousSize;
    LongIterator it = (initial ? live.keySet() : changes).iterator();
    while (it.hasNext()) {
      long key = it.nextLong();
      int y = SectionPos.y(key) - MIN;
      if (y < 0 || y >= HEIGHT) {
        previous = null;
        return live.clone();
      }
      long xz = SectionPos.getZeroNode(key);
      DataLayer layer = live.get(key);
      Column column = columns.get(xz);
      if (column == null && layer == null) continue;
      if (column == null || column.owner != owner) {
        column = new Column(owner, column);
        columns.put(xz, column);
      }
      if (column.values[y] == null) {
        if (layer == null) continue;
        column.count++;
        entries++;
      }
      column.values[y] = layer;
      if (layer == null) {
        entries--;
        if (--column.count == 0) columns.remove(xz);
      }
    }
    // Defer to vanilla if a different light implementation omitted changes.
    if (entries != live.size()) {
      previous = null;
      return live.clone();
    }
    previousSize = entries;
    previous = columns;
    return new Visible(columns, live.size());
  }

  // The protected backing field of a published DataLayerStorageMap is typed as a
  // concrete fastutil map. Vanilla reads it only via get(long) and containsKey(long).
  // An explicit copy must produce an ordinary independent, writable section map.
  private static final class Visible extends Long2ObjectOpenHashMap<DataLayer> {
    private final Long2ObjectOpenHashMap<Column> columns;

    private final int entries;

    Visible(Long2ObjectOpenHashMap<Column> columns, int entries) {
      super(0);
      this.columns = columns;
      this.entries = entries;
    }

    @Override
    public DataLayer get(long key) {
      int y = SectionPos.y(key) - MIN;
      Column c = columns.get(SectionPos.getZeroNode(key));
      return c == null || y < 0 || y >= HEIGHT ? null : c.values[y];
    }

    @Override
    public boolean containsKey(long key) {
      return get(key) != null;
    }

    @Override
    public int size() {
      return entries;
    }

    @Override
    public boolean isEmpty() {
      return entries == 0;
    }

    @Override
    public DataLayer getOrDefault(long key, DataLayer fallback) {
      DataLayer layer = get(key);
      return layer == null ? fallback : layer;
    }

    // Allow diagnostic tools to enumerate the view without exposing shared columns.
    @Override
    public Long2ObjectMap.FastEntrySet<DataLayer> long2ObjectEntrySet() {
      return clone().long2ObjectEntrySet();
    }

    @Override
    public LongSet keySet() {
      return clone().keySet();
    }

    @Override
    public ObjectCollection<DataLayer> values() {
      return clone().values();
    }

    @Override
    public boolean containsValue(Object value) {
      return clone().containsValue(value);
    }

    @Override
    public int hashCode() {
      return clone().hashCode();
    }

    @Override
    public DataLayer put(long key, DataLayer data) {
      throw new UnsupportedOperationException("Published light view");
    }

    @Override
    public DataLayer remove(long key) {
      throw new UnsupportedOperationException("Published light view");
    }

    @Override
    public Long2ObjectOpenHashMap<DataLayer> clone() {
      var result = new Long2ObjectOpenHashMap<DataLayer>(entries);
      for (var e : columns.long2ObjectEntrySet()) {
        long key = e.getLongKey();
        var values = e.getValue().values;
        for (int i = 0; i < HEIGHT; i++)
          if (values[i] != null)
            result.put(SectionPos.asLong(SectionPos.x(key), i + MIN, SectionPos.z(key)), values[i]);
      }
      return result;
    }
  }
}
