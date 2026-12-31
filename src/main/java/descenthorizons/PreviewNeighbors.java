package descenthorizons;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Comparator;

/**
 * DH 3.5.0 accumulates heights throughout a tile, then reads rank n/2 after each sort, where n is
 * the current cell's neighbor count (at most eight). No later insertion can move a discarded value
 * into the first five ranks. Preserve ties and DH's supplied ordering, including at tile
 * boundaries.
 */
public final class PreviewNeighbors extends LongArrayList {
  public PreviewNeighbors() {
    super(5 + 8);
  }

  @Override
  public void sort(Comparator<? super Long> order) {
    super.sort(order);
    if (size() > 5) size(5);
  }
}
