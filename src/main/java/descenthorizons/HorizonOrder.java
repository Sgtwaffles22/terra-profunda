package descenthorizons;

import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import java.util.ArrayList;
import java.util.Comparator;

/** Rank only DH's existing requests. One instance per tree, accessed by its retrieval worker. */
public final class HorizonOrder {
  private static final int SLOTS = 8;
  private final int[] indices = new int[SLOTS];
  private final double[] ranks = new double[SLOTS];
  private int turn;
  // Only used by the retrieval worker. Reuse only the arrays between passes.
  private final ArrayList<Long> wider = new ArrayList<>();
  private final ArrayList<Long> ordinary = new ArrayList<>();

  /** Alternate on actual admissions, not repeated polling of a full queue. */
  public void submitted() {
    turn = (turn + 1) & 3;
  }

  /**
   * DH surface mode still builds four-chunk-wide sections at its finest resolution. Let larger
   * missing tiles fill the horizon first. Stable partitioning keeps each group's nearest-edge order,
   * and one in four slots is reserved for the small gaps even with single-slot admissions.
   */
  public void previews(
      ArrayList<Long> positions, DhBlockPos2D focus, Comparator<Long> nativeOrder, Priority priority) {
    if (positions.size() < 2) return;
    positions.sort(RefreshBatch.nearestGap(focus, nativeOrder));
    for (Long pos : positions) (priority.broad(pos) ? wider : ordinary).add(pos);
    int wide = 0, regular = 0;
    for (int i = 0; i < positions.size(); ++i) {
      boolean preferWide = ((turn + i) & 3) != 3;
      boolean takeWide = regular == ordinary.size() || (preferWide && wide < wider.size());
      positions.set(i, takeWide ? wider.get(wide++) : ordinary.get(regular++));
    }
    ordinary.clear();
    wider.clear();
  }

  public void arrange(
      ArrayList<Long> positions,
      DhBlockPos2D focus,
      Comparator<Long> nativeOrder,
      double progress,
      double forwardX,
      double forwardZ,
      int vanillaRadius) {
    if (positions.size() < 2) return;
    positions.sort(RefreshBatch.nearestGap(focus, nativeOrder));
    var priority = new Priority(focus, progress, forwardX, forwardZ, vanillaRadius);
    if (!priority.active()) return;
    // Keep the ordinary nearest-gap order for every other slot and for the entire tail.
    // A small sorted prefix avoids allocating a second list, or scoring on every comparison.
    int size = 0;
    for (int i = 0; i < positions.size(); i++) {
      double rank = priority.score(positions.get(i));
      if (size == SLOTS && rank >= ranks[SLOTS - 1]) continue;
      int at = Math.min(size, SLOTS - 1);
      while (at > 0 && rank < ranks[at - 1]) {
        ranks[at] = ranks[at - 1];
        indices[at] = indices[at - 1];
        --at;
      }
      ranks[at] = rank;
      indices[at] = i;
      if (size < SLOTS) size++;
    }
    for (int i = 0; i < size; i++) {
      int slot = 2 * i + (turn & 1);
      int current = indices[i];
      if (current <= slot) continue;
      positions.add(slot, positions.remove(current));
      for (int j = i + 1; j < size; j++) {
        if (indices[j] >= slot && indices[j] < current) indices[j]++;
      }
    }
  }

  /** Immutable for a complete native reduction, even if the player turns mid-pass. */
  public static final class Priority {
    private final int x, z, fringe;
    private final double startup, dx, dz;

    public Priority(
        DhBlockPos2D focus, double progress, double forwardX, double forwardZ, int vanillaRadius) {
      x = focus.x;
      z = focus.z;
      fringe = (Math.clamp(vanillaRadius, 0, 128) + 2) * 16;
      startup = Double.isFinite(progress) ? 1 - Math.clamp(progress, 0., 1.) : 0.;
      double length = Math.hypot(forwardX, forwardZ);
      boolean heading = Double.isFinite(length) && length > 1e-6;
      dx = heading ? forwardX / Math.max(1., length) : 0;
      dz = heading ? forwardZ / Math.max(1., length) : 0;
    }

    public boolean active() {
      return startup > 0 || dx != 0 || dz != 0;
    }

    public boolean broad(long pos) {
      if (DhSectionPos.getDetailLevel(pos) < 7) return false;
      int distance = Math.max(Math.abs(DhSectionPos.getCenterBlockPosX(pos) - x),
          Math.abs(DhSectionPos.getCenterBlockPosZ(pos) - z));
      int half = DhSectionPos.getBlockWidth(pos) / 2;
      return distance + half > fringe && distance - half <= Math.max(64 * 16, fringe + 32 * 16);
    }

    public double previewScore(long pos) {
      // Separate priority bands. Even a very coarse parent intersecting the horizon qualifies.
      double rank = score(pos);
      return broad(pos) ? Math.min(rank, 4096) - 8192 : rank;
    }

    public double score(long pos) {
      int rx = DhSectionPos.getCenterBlockPosX(pos) - x;
      int rz = DhSectionPos.getCenterBlockPosZ(pos) - z;
      int distance = Math.max(Math.abs(rx), Math.abs(rz));
      int half = DhSectionPos.getBlockWidth(pos) / 2;
      int gap = Math.max(0, distance - half);
      // At most six chunks of forward bias. Never let a far corner displace the whole ring.
      double front = distance == 0 ? 0 : Math.clamp((rx * dx + rz * dz) / distance, 0., 1.);
      double score = gap - 96 * front;
      // DH 3.5's native surface path starts at section level 7. Favour compact tiles
      // intersecting the first band outside the normal render distance plus its two-chunk fringe.
      int level = DhSectionPos.getDetailLevel(pos);
      if (startup > 0
          && level >= 7
          && level <= 9
          && distance + half > fringe
          && gap <= fringe + 18 * 16) {
        double preview = Math.abs(distance - fringe - 64) + half - fringe - 384;
        score += startup * (preview - gap);
      }
      return score;
    }
  }
}
