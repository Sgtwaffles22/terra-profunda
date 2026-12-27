package descent;

import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * A fixed ring of read-only copies for the vanilla terrain renderer. Never cache a chunk or a
 * level.
 */
public final class RenderSnapshots {
  private static final int CAPACITY =
      Math.clamp(Integer.getInteger("descent.renderSnapshots", 4096), 0, 16384);
  private static final Entry[] ring = new Entry[CAPACITY];
  private static int cursor;

  public interface Source {
    Entry descent$snapshot();

    void descent$remember(Entry entry);
  }

  public static final class Entry {
    private volatile PalettedContainer<?> data;

    private Entry() {}
  }

  public static boolean enabled() {
    return CAPACITY > 0;
  }

  // Source and snapshot always have the same element type. Invalidation only
  // drops the link. Previously submitted mesh jobs still own unchanged copies.
  @SuppressWarnings("unchecked")
  public static <T> PalettedContainer<T> copy(PalettedContainer<T> states) {
    if (!enabled()
        || states.getClass() != PalettedContainer.class
        || !(states instanceof Source source)) return states.copy();
    Entry entry = source.descent$snapshot();
    if (entry != null) {
      var cached = entry.data;
      if (cached != null) return (PalettedContainer<T>) cached;
    }
    // Publish an empty entry first so an overlapping edit can invalidate it
    // even if it finishes before the copy is ready.
    var pending = new Entry();
    source.descent$remember(pending);
    var result = states.copy();
    retain(pending, result);
    return result;
  }

  private static synchronized void retain(Entry next, PalettedContainer<?> data) {
    Entry previous = ring[cursor];
    if (previous != null) previous.data = null;
    next.data = data;
    ring[cursor] = next;
    if (++cursor == ring.length) cursor = 0;
  }

  private RenderSnapshots() {}
}
