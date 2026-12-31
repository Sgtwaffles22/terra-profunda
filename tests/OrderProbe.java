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

  // Literal 4.1.7 selection loop used as a reference for the bounded ranking pass.
  private static void compareSpread() {
    var random = new Random(417);
    var order = new HorizonOrder();
    int turn = 0;
    for (int pass = 0; pass < 2000; pass++) {
      var focus = new DhBlockPos2D(random.nextInt(8192) - 4096, random.nextInt(8192) - 4096);
      var priority = new HorizonOrder.Priority(focus, pass % 3 * .5,
          random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1, random.nextInt(129));
      var actual = new ArrayList<Long>();
      int count = pass < 32 ? pass : random.nextInt(300);
      for (int i = 0; i < count; i++) {
        if (i > 0 && random.nextInt(4) == 0) actual.add(actual.get(random.nextInt(i)));
        else actual.add(pos(6 + random.nextInt(6), random.nextInt(64) - 32, random.nextInt(64) - 32));
      }
      var expected = new ArrayList<>(actual);
      expected.sort(RefreshBatch.nearestGap(focus, nativeOrder));
      for (int i = 0; i < Math.min(8, count); i++) {
        int phase = (turn + i) & 3;
        if (phase == 3) continue;
        int best = i;
        double rank = Double.POSITIVE_INFINITY;
        for (int j = i; j < count; j++) {
          double score = priority.spreadScore(expected.get(j), phase);
          if (score < rank) {
            best = j;
            rank = score;
          }
        }
        if (best != i) expected.add(i, expected.remove(best));
      }
      order.spread(actual, focus, nativeOrder, priority);
      check(actual.equals(expected));
      int admitted = random.nextInt(Math.min(8, count) + 1);
      for (int i = 0; i < admitted; i++) order.submitted();
      turn = (turn + admitted) & 3;
    }
    System.out.println("All 2000 mixed queues matched the repeated selection reference");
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
    for(int n=0; n<4; n++) {
      var sequence = new HorizonOrder();
      for(int skip=0; skip<n; skip++)sequence.submitted();
      long fine=pos(6,4,0);
      var mixed = new ArrayList<>(List.of(local,far,fine,far,forward,rear));
      var keep = new ArrayList<>(mixed);
      sequence.spread(mixed,focus,nativeOrder,priority);
      if(n==1) check(mixed.getFirst()==far);
      else if(n==3) check(mixed.getFirst()==local);
      else check(List.of(fine,forward,rear).contains(mixed.getFirst()));
      mixed.sort(nativeOrder);
      keep.sort(nativeOrder);
      check(mixed.equals(keep));
    }
    System.out.println("Near gap, outer preview and native turns passed");
    long middle = pos(8, 2, 0);
    var paced = new HorizonOrder();
    for (int round = 0; round < 80; round++) {
      var requests = new ArrayList<>(List.of(local, forward, far, middle, rear, far));
      paced.spread(requests, focus, nativeOrder, priority);
      long target = switch (round & 3) {
        case 0 -> forward;
        case 1 -> far;
        case 2 -> forward;
        default -> local;
      };
      check(requests.getFirst() == target);
      paced.submitted();
    }
    System.out.println("80 single-slot admissions preserved near, outer, near and native turns");
    compareSpread();
    var explore = new ArrayList<>(List.of(rear,local,forward));
    new HorizonOrder().arrange(explore,focus,nativeOrder,1,1,0,12);
    check(explore.getFirst()==forward && explore.get(1)==local);
    var preview = new ArrayList<>(List.of(rear,local,forward));
    new HorizonOrder().previews(preview,focus,nativeOrder,priority);
    check(preview.getFirst()==forward);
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
