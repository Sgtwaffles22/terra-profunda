import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import descenthorizons.RefreshBatch;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class RefreshProbe {
  private static void check(boolean ok, String what) {
    if (!ok) throw new AssertionError(what);
  }

  /** Nine neighbours, one edit per 50 ms for a second, one tree tick per 25 ms. */
  private static int burst(int waiting) {
    var batch = new RefreshBatch();
    var nativeQueue = new ArrayDeque<Long>();
    var latest = new int[9];
    int count = 0;
    for (int ms = 0; ms <= 1500; ms += 25) {
      long now = ms * 1_000_000L;
      if (ms <= 1000 && ms % 50 == 0)
        for (long key = 0; key < 9; ++key) check(batch.offer(key, now), "lost edit");
      batch.drain(nativeQueue, waiting, 25, now);
      while (!nativeQueue.isEmpty()) {
        int key = nativeQueue.remove().intValue();
        latest[key] = ms;
        ++count;
      }
      if (ms == 500) {
        for (int tick : latest) check(tick == 500, "continuous edits starved");
      }
    }
    for (int tick : latest) check(tick >= 1000, "last edit never handed off");
    check(!batch.hasPending(), "lingering edits");
    return count;
  }

  public static void main(String[] args) throws Exception {
    int idle = burst(0), loaded = burst(100);
    check(idle == 18 && loaded == 18, "duplicate redraws during burst");
    System.out.println("DH repeated edit handoffs, 189 notices, idle " + idle + ", busy " + loaded);

    var batch = new RefreshBatch();
    var nativeQueue = new ArrayDeque<Long>();
    long start = Long.MAX_VALUE - 100_000_000L;
    for (long key = -32; key < 32; ++key) check(batch.offer(key, start), "rejected first notice");
    batch.drain(nativeQueue, 0, 25, start + 124_999_999L);
    check(nativeQueue.isEmpty(), "early dispatch");
    batch.drain(nativeQueue, 0, 25, start + 125_000_000L);
    check(nativeQueue.size() == 12 && nativeQueue.getFirst() == -32L, "unbounded admission");
    var delivered = new HashSet<>(nativeQueue);
    nativeQueue.clear();
    check(batch.offer(-32L, start + 130_000_000L), "lost update after handoff");
    batch.drain(nativeQueue, 100, 25, start + 249_999_999L);
    check(nativeQueue.isEmpty(), "backlog did not extend quiet period");
    batch.drain(nativeQueue, 100, 25, start + 250_000_000L);
    check(nativeQueue.size() == 1 && delivered.add(nativeQueue.remove()), "stalled or flooded");
    for (int i = 0; i < 1000; i++) batch.offer(31L, start + 499_999_999L);
    batch.offer(-32L, start + 499_999_999L);
    batch.drain(nativeQueue, 100, 25, start + 500_000_000L);
    delivered.addAll(nativeQueue);
    check(nativeQueue.size() == 51 && delivered.size() == 64, "fresh notices flushed with old");
    nativeQueue.clear();
    batch.drain(nativeQueue, 100, 25, start + 630_000_000L);
    check(nativeQueue.size() == 1 && nativeQueue.remove() == -32L, "missing final edit");

    batch.offer(1L, 0L);
    batch.offer(2L, 0L);
    batch.offer(1L, 190_000_000L);
    batch.offer(1L, 10_000_000L); // Worker timestamped before the previous producer got the lock.
    batch.drain(nativeQueue, 0, 25, 200_000_000L);
    check(nativeQueue.size() == 1 && nativeQueue.remove() == 2L, "hot tile blocks quiet one");
    nativeQueue.add(1L); // DH still has an upload retry to consume.
    batch.drain(nativeQueue, 0, 25, 210_000_000L);
    check(
        nativeQueue.size() == 1 && nativeQueue.remove() == 1L && !batch.hasPending(),
        "native retry was duplicated or dropped");
    batch.offer(1L, 220_000_000L);
    batch.drain(nativeQueue, 0, 25, 345_000_000L);
    check(nativeQueue.size() == 1 && nativeQueue.remove() == 1L, "edit after retry suppressed");

    batch.offer(1L, 100_000_000L);
    batch.offer(2L, 200_000_000L);
    batch.offer(3L, 0L); // Older notice published late by another worker.
    batch.drain(nativeQueue, 100, 25, 500_000_000L);
    check(
        nativeQueue.size() == 2 && nativeQueue.remove() == 1L && nativeQueue.remove() == 3L,
        "out-of-order notice missed its deadline");
    batch.drain(nativeQueue, 100, 25, 700_000_000L);
    check(nativeQueue.size() == 1 && nativeQueue.remove() == 2L, "missing younger notice");

    for (long k = 0; k <= 4096; ++k) if (!batch.offer(k, 0L)) nativeQueue.add(k);
    check(nativeQueue.size() == 1 && nativeQueue.getFirst() == 4096L, "overflow must pass through");
    batch.drain(nativeQueue, 80, 25, 500_000_000L);
    check(new HashSet<>(nativeQueue).size() == 4097, "overflow lost position");
    nativeQueue.clear();
    var go = new CountDownLatch(1);
    try (var pool = Executors.newFixedThreadPool(4)) {
      var tasks = new ArrayList<java.util.concurrent.Future<?>>();
      for (int i = 0; i < 4; i++) {
        int startAt = i * 256;
        tasks.add(
            pool.submit(
                () -> {
                  go.await();
                  for (long r = 0; r < 100; r++)
                    for (long k = startAt; k < startAt + 512; k++)
                      check(batch.offer(k, 0L), "under capacity");
                  return null;
                }));
      }
      go.countDown();
      for (var task : tasks) task.get(10, TimeUnit.SECONDS);
    }
    batch.drain(nativeQueue, 100, 25, 500_000_000L);
    check(
        nativeQueue.size() == 1280 && new HashSet<>(nativeQueue).size() == 1280, "worker overlap");
    var focus = new DhBlockPos2D(0, 0);
    Comparator<Long> nativeOrder =
        Comparator.comparingInt(key -> DhSectionPos.getManhattanBlockDistance(key, focus));
    var rank = RefreshBatch.nearestGap(focus, nativeOrder);
    var diagonal = DhSectionPos.encode((byte) 6, -4, -4);
    var farther = DhSectionPos.encode((byte) 6, 5, 0);
    var tie = DhSectionPos.encode((byte) 6, 3, 0);
    check(
        nativeOrder.compare(diagonal, farther) > 0 && rank.compare(diagonal, farther) < 0,
        "gap just outside view must precede further tile");
    check(rank.compare(diagonal, tie) == nativeOrder.compare(diagonal, tie), "tie order");
    var positions = new ArrayList<Long>();
    for (byte level = 6; level <= 11; ++level)
      for (int x = -12; x <= 12; x++)
        for (int z = -12; z <= 12; z++) positions.add(DhSectionPos.encode(level, x, z));
    var requests = new HashSet<>(positions);
    positions.sort(rank);
    check(
        positions.size() == requests.size() && requests.equals(new HashSet<>(positions)),
        "changed requests");
    System.out.println(
        "DH refresh concurrency, bounded backlog, wraparound, pass-through and "
            + positions.size()
            + " gap priorities passed");
  }
}
