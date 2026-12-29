package descenthorizons;

import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import com.seibel.distanthorizons.core.render.QuadTree.LodQuadTree;
import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Queue;

/**
 * Dirty render positions only. Never hold chunks, GPU buffers or generator tasks. Multiple DH
 * workers can publish to the same tree while the client consumes notifications.
 */
public final class RefreshBatch {
  private static final int CAP = 4096;
  private static final long WINDOW = 125_000_000L;
  private static final long BUSY_WINDOW = 250_000_000L;
  private static final long COVERED_WINDOW = 325_000_000L;
  private static final long COVERED_BUSY_WINDOW = 375_000_000L;
  private static final long DEADLINE = 500_000_000L;
  private final LinkedHashMap<Long, Notice> pending = new LinkedHashMap<>();

  public interface Coverage {
    boolean descentHorizons$covered();
  }

  private static boolean covered(LodRenderSection section) {
    return section instanceof Coverage hit && section.canRender() && hit.descentHorizons$covered();
  }

  // Accessed only under the DH tree tick lock. Remember the displaced position, never its mesh.
  private boolean deferred;
  private long nextRedraw;

  /**
   * DH already loads absent buffers first, but even a blank uploaded buffer counts as renderable.
   * Promote up to two nearby incomplete sections ahead of the first covered redraw. Keep native
   * order within each group and give the displaced redraw first refusal on the next pass, even if
   * the executor had only one free slot or was entirely full this tick.
   */
  public void prioritize(ArrayList<LodRenderSection> loads, int waiting, double progress) {
    if (loads.size() < 2 || (progress >= 1 && waiting <= 0)) {
      deferred = false;
      return;
    }
    int limit = Math.min(64, loads.size());
    int first = 0;
    while (first < limit && !covered(loads.get(first))) ++first;
    if (first >= limit) return;
    long pos = loads.get(first).pos;
    if (deferred && nextRedraw == pos) return;
    deferred = false;
    int slot = first;
    for (int i = first + 1; i < limit && slot < first + 2; i++) {
      LodRenderSection candidate = loads.get(i);
      if (covered(candidate)) continue;
      for (int j = i; j > slot; --j) loads.set(j, loads.get(j - 1));
      loads.set(slot++, candidate);
      nextRedraw = pos;
      deferred = true;
    }
  }

  private static final class Notice {
    final long first;
    long last;
    boolean coalescing;

    Notice(long now) {
      first = last = now;
    }
  }

  /** A false result hands this notification straight back to DH. */
  public synchronized boolean offer(Long pos, long now) {
    var notice = pending.get(pos);
    if (notice != null) {
      // Workers can timestamp updates in a different order from acquiring this lock.
      if (now - notice.last > 0) {
        notice.last = now;
        notice.coalescing = false;
      }
    } else {
      if (pending.size() >= CAP) return false;
      pending.put(pos, new Notice(now));
    }
    return true;
  }

  public synchronized boolean hasPending() {
    return !pending.isEmpty();
  }

  public void drain(Queue<Long> destination, int waiting, int threshold, long now) {
    drain(destination, waiting, threshold, now, null, 1.0);
  }

  /**
   * Called just before DH polls its queue, under the tree tick lock. DH retries sections that were
   * uploading last tick. Such an upcoming refresh already covers edits received before this drain.
   * An edit received after the lock is released always starts a new notice.
   */
  public synchronized void drain(
      Queue<Long> destination,
      int waiting,
      int threshold,
      long now,
      LodQuadTree tree,
      double progress) {
    if (pending.isEmpty()) return;
    if (!destination.isEmpty()) {
      int remaining = CAP;
      for (Long queued : destination) {
        pending.remove(queued);
        if (pending.isEmpty() || --remaining == 0) break;
      }
    }

    // Keep the quiet period local to each position. A constantly updated tile still gets a
    // refresh after half a second, without flushing unrelated, newly changed tiles with it.
    int room = threshold / 2 - Math.max(0, waiting);
    long quiet = room <= 0 ? BUSY_WINDOW : WINDOW;
    int budget = Math.max(1, room);
    var iterator = pending.entrySet().iterator();
    while (iterator.hasNext()) {
      var entry = iterator.next();
      var notice = entry.getValue();
      // Do not break on an exhausted budget. Workers may have enqueued an older notice
      // behind this one, and its deadline still applies.
      if (now - notice.first < DEADLINE && (budget <= 0 || now - notice.last < quiet)) continue;
      // Batch only redraws for already filled terrain. Keep gaps and unavailable sections
      // on their usual schedule, and always pass the final edit through by the same deadline.
      if (tree != null
          && (progress < 1 || room <= 0)
          && now - notice.first < DEADLINE
          && now - notice.last < (room <= 0 ? COVERED_BUSY_WINDOW : COVERED_WINDOW)
          && (notice.coalescing || covered(tree.tryGetValue(entry.getKey())))) {
        // Only one tree traversal per quiet spell even on a high refresh rate display.
        notice.coalescing = true;
        continue;
      }
      destination.add(entry.getKey());
      iterator.remove();
      --budget;
    }
  }

  /** Rank already-missing tiles by the nearest edge of their footprint, including diagonals. */
  public static Comparator<Long> nearestGap(DhBlockPos2D target, Comparator<? super Long> normal) {
    return (left, right) -> {
      int a = Math.max(0, DhSectionPos.getChebyshevSignedBlockDistance(left, target));
      int b = Math.max(0, DhSectionPos.getChebyshevSignedBlockDistance(right, target));
      return a == b ? normal.compare(left, right) : Integer.compare(a, b);
    };
  }
}
