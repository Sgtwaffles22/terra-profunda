package descenthorizons;

import static com.seibel.distanthorizons.core.util.RenderDataPointReducingList.NULL;

import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import java.util.function.IntUnaryOperator;

/** Fast paths for reducing vertical columns in Distant Horizons 3.5.0. */
public final class VerticalMerge {
  private VerticalMerge() {}

  /**
   * DH sorts the index by increasing lower Y. Its own columns normally arrive top first.
   * Prove a strict order before writing anything so ties and mixed input still go through DH.
   */
  public static boolean sortIfOrdered(RenderDataPointReducingList list, int count) {
    if (count < 2) return true;
    int previous = list.getMinY(list.getSortingIndex(0));
    boolean descending = previous > list.getMinY(list.getSortingIndex(1));
    for (int i = 1; i < count; i++) {
      int y = list.getMinY(list.getSortingIndex(i));
      if (descending ? y >= previous : y <= previous) return false;
      previous = y;
    }
    if (descending) {
      for (int i = 0, j = count - 1; i < j; i++, j--) {
        int index = list.getSortingIndex(i);
        list.setSortingIndex(i, list.getSortingIndex(j));
        list.setSortingIndex(j, index);
      }
    }
    return true;
  }

  public static boolean run(
      RenderDataPointReducingList list, int limit, IntUnaryOperator tryMerge) {
    int rejected = NULL;
    int node = list.getSmallest();
    while (node != NULL) {
      if (list.getSizeWithoutAir() <= limit) return true;
      int before = list.getSizeWithAir();
      int lower = list.getLower(node);
      int next = tryMerge.applyAsInt(node);
      if (list.getSizeWithAir() == before) {
        // DH left this node unchanged and advanced in size order.
        rejected = node;
      } else if (rejected != NULL) {
        // DH joins equal-alpha neighbours, keeping the upper node. A rejected node
        // cannot belong to such a pair. The merged node only grows, so the sorted
        // prefix of rejections is stable unless a model barrier was removed.
        if (list.isModel(node) || (lower != NULL && list.isModel(lower))) {
          rejected = NULL;
        } else {
          next = list.getBigger(rejected);
        }
      }
      node = next;
    }
    return false;
  }
}
