import descenthorizons.PreviewNeighbors;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Random;

/** Compare every rank the DH 3.5.0 smoother can request against its full history. */
public class PreviewNeighborsTest {
  public static void main(String[] args) {
    Random random = new Random(412);
    for (Comparator<Long> order :
        java.util.List.of(Comparator.<Long>naturalOrder(), Comparator.<Long>reverseOrder())) {
      LongArrayList scratch = new PreviewNeighbors();
      var full = new ArrayList<Long>();
      for (int tile = 0; tile < 16; tile++) {
        scratch.clear();
        full.clear();
        for (int cell = 0; cell < 1024; cell++) {
          int n = random.nextInt(9);
          if (n == 0) continue;
          for (int j = 0; j < n; j++) {
            long value = random.nextInt(300);
            int i = java.util.Collections.binarySearch(full, value, order);
            full.add(i < 0 ? ~i : i, value);
            scratch.add(value);
          }
          scratch.sort(order);
          if (scratch.size() > 5 || scratch.getLong(n / 2) != full.get(n / 2))
            throw new AssertionError(cell);
        }
      }
    }
  }
}
