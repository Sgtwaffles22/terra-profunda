import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import descenthorizons.HorizonOrder;
import descenthorizons.RefreshBatch;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public final class OrderProbe {
  private static final Comparator<Long> nativeOrder = Long::compare;

  private static long pos(int level, int x, int z) {
    return DhSectionPos.encode((byte) level, x, z);
  }

  private static void check(boolean b) {
    if (!b) throw new AssertionError("DH priority ordering");
  }

  public static void main(String[] args) {
    var focus = new DhBlockPos2D(0, 0);
    long rear = pos(7, -3, 0),
        forward = pos(7, 2, 0),
        local = pos(6, 0, 0),
        covered = pos(7, 0, 0),
        far = pos(8, 8, 0);
    var positions = new ArrayList<>(List.of(rear, far, local, forward));
    var order = new HorizonOrder();
    order.arrange(positions, focus, nativeOrder, 0, 1, 0, 12);
    check(positions.get(0) == forward && positions.get(1) == local);
    // A full queue must not consume a turn. A single actual admission must.
    order.arrange(positions, focus, nativeOrder, 0, -1, 0, 12);
    check(positions.get(0) == rear && positions.get(1) == local);
    order.submitted();
    order.arrange(positions, focus, nativeOrder, 0, 1, 0, 12);
    check(positions.get(0) == local && positions.get(1) == forward);
    order.submitted();
    positions.add(covered);
    order.arrange(positions, focus, nativeOrder, 0, 1, 0, 12);
    check(positions.get(0) == forward);
    var expected = new ArrayList<>(positions);
    expected.sort(RefreshBatch.nearestGap(focus, nativeOrder));
    order.arrange(positions, focus, nativeOrder, 1, 0, 0, 12);
    check(positions.equals(expected));
    order.arrange(positions, focus, nativeOrder, 1, Double.NaN, Double.NaN, 12);
    check(positions.equals(expected));
    var negative = new DhBlockPos2D(-256, -512);
    positions = new ArrayList<>(List.of(pos(7, -5, -4), pos(7, 0, -4)));
    order.arrange(positions, negative, nativeOrder, 1, 1, 0, 12);
    check(positions.getFirst() == pos(7, 0, -4));
    for (int capacity = 1; capacity <= 2; capacity++) {
      var mixed = new ArrayList<Long>();
      for (int x = -5; x < 5; x++)
        for (int z = -5; z < 5; z++)
          for (int level = 6; level <= 9; level++) mixed.add(pos(level, x, z));
      mixed.add(local);
      mixed.add(local);
      var original = new ArrayList<>(mixed);
      Collections.shuffle(mixed, new Random(122));
      var fetched = new ArrayList<Long>();
      var sequence = new HorizonOrder();
      while (!mixed.isEmpty()) {
        var first = Collections.min(mixed, RefreshBatch.nearestGap(focus, nativeOrder));
        sequence.arrange(mixed, focus, nativeOrder, 0, 1, 0, 12);
        if (mixed.size() >= 2) check(mixed.getFirst().equals(first) || mixed.get(1).equals(first));
        if (capacity == 1 && fetched.size() % 2 == 1) check(mixed.getFirst().equals(first));
        for (int i = 0; i < capacity && !mixed.isEmpty(); i++) {
          fetched.add(mixed.removeFirst());
          sequence.submitted();
        }
      }
      fetched.sort(nativeOrder);
      original.sort(nativeOrder);
      check(fetched.equals(original));
    }
    // Preview phase. Include duplicates and check the true admission cadence across batches.
    var priority = new HorizonOrder.Priority(focus, 0, 1, 0, 12);
    check(priority.broad(forward) && !priority.broad(local) && !priority.broad(covered));
    check(!priority.broad(far) && priority.broad(pos(10, -1, 0)));
    check(priority.previewScore(pos(9, 1, 0)) < priority.previewScore(local));
    for (int capacity : new int[] {1, 2, 3, 4, 11, 100}) {
      var mixed = new ArrayList<Long>();
      for (int i = 0; i < 37; ++i) {
        mixed.add(local);
        mixed.addAll(List.of(forward, rear, pos(8, -3, 1)));
      }
      Collections.shuffle(mixed, new Random(12));
      var original = new ArrayList<>(mixed);
      var sequence = new HorizonOrder();
      var fetched = new ArrayList<Long>();
      while (!mixed.isEmpty()) {
        sequence.previews(mixed, focus, nativeOrder, priority);
        sequence.previews(mixed, focus, nativeOrder, priority);
        for (int i = 0; i < capacity && !mixed.isEmpty(); ++i) {
          check(priority.broad(mixed.getFirst()) == (fetched.size() % 4 != 3));
          fetched.add(mixed.removeFirst());
          sequence.submitted();
        }
      }
      original.sort(nativeOrder);
      fetched.sort(nativeOrder);
      check(original.equals(fetched));
    }
    System.out.println("Preview pass 3:1 across six queue sizes, negative positions and duplicates passed");
    System.out.println(
        "DH startup previews, camera bias, backpressure, alternating dispatch and complete queue"
            + " drain passed");
  }
}
