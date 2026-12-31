package descenthorizons;

import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import java.util.ArrayList;
import java.util.Comparator;

/** Rank only DH's existing requests. One instance per tree, accessed by its retrieval worker. */
public final class HorizonOrder {
  private static final int SLOTS = 8;
  private final Picks near = new Picks();
  private final Picks expansion = new Picks();

  // A pass moves at most eight entries. Even if every earlier choice consumes a
  // candidate, the best remaining choice is still among the original top eight.
  private static final class Picks {
    final int[] indices = new int[SLOTS];
    final double[] ranks = new double[SLOTS];
    int size;

    void offer(int index, double rank) {
      if (size == SLOTS && rank >= ranks[SLOTS - 1]) return;
      int at = Math.min(size, SLOTS - 1);
      while (at > 0 && rank < ranks[at - 1]) {
        ranks[at] = ranks[at - 1];
        indices[at] = indices[at - 1];
        --at;
      }
      ranks[at] = rank;
      indices[at] = index;
      if (size < SLOTS) size++;
    }

    int first(int slot) {
      for (int i = 0; i < size; i++) if (indices[i] >= slot) return indices[i];
      return slot;
    }

    // Track occurrences by index so ties and duplicate positions stay stable.
    void moved(int from, int slot) {
      for (int i = 0; i < size; i++) {
        if (indices[i] == from) indices[i] = slot;
        else if (indices[i] >= slot && indices[i] < from) indices[i]++;
      }
    }
  }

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
   * missing tiles fill the horizon first. Stable partitioning keeps each group's nearest-edge
   * order, and one in four slots is reserved for the small gaps even with single-slot admissions.
   */
  public void previews(
      ArrayList<Long> positions,
      DhBlockPos2D focus,
      Comparator<Long> nativeOrder,
      Priority priority) {
    if (positions.size() < 2) return;
    positions.sort(RefreshBatch.nearestGap(focus, nativeOrder));
    for (Long pos : positions) (priority.broad(pos) ? wider : ordinary).add(pos);
    // Reserve the first broad slot for the missing tile just past the view
    // edge in front of the camera. Leave the remaining distance order intact.
    if (wider.size() > 1 && priority.active()) {
      int best = 0;
      double closest = priority.score(wider.get(0));
      for (int i = 1; i < wider.size(); i++) {
        double score = priority.score(wider.get(i));
        if (score < closest) {
          best = i;
          closest = score;
        }
      }
      if (best != 0) wider.add(0, wider.remove(best));
    }
    int wide = 0, regular = 0;
    for (int i = 0; i < positions.size(); ++i) {
      boolean preferWide = ((turn + i) & 3) != 3;
      boolean takeWide = regular == ordinary.size() || (preferWide && wide < wider.size());
      positions.set(i, takeWide ? wider.get(wide++) : ordinary.get(regular++));
    }
    ordinary.clear();
    wider.clear();
  }

  // The native tree already filtered these positions. Reorder a bounded prefix of choices
  // without synthesizing positions. Both fine and coarse gaps can intersect the inner rim.
  public void spread(ArrayList<Long> positions, DhBlockPos2D focus,
      Comparator<Long> nativeOrder, Priority priority) {
    if (positions.size() < 2) return;
    positions.sort(RefreshBatch.nearestGap(focus, nativeOrder));
    near.size = expansion.size = 0;
    for (int i = 0; i < positions.size(); ++i)
      priority.rankSpread(positions.get(i), i, near, expansion);
    int slots = Math.min(SLOTS, positions.size());
    for (int i = 0; i < slots; i++) {
      int phase = (turn + i) & 3;
      if (phase == 3) continue;
      int best = (phase == 1 ? expansion : near).first(i);
      if (best != i) {
        positions.add(i, positions.remove(best));
        near.moved(best, i);
        expansion.moved(best, i);
      }
    }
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
    near.size = 0;
    for (int i = 0; i < positions.size(); i++) near.offer(i, priority.score(positions.get(i)));
    for (int i = 0; i < near.size; i++) {
      int slot = 2 * i + (turn & 1);
      int current = near.indices[i];
      if (current <= slot) continue;
      positions.add(slot, positions.remove(current));
      near.moved(current, slot);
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
      int distance =
          Math.max(
              Math.abs(DhSectionPos.getCenterBlockPosX(pos) - x),
              Math.abs(DhSectionPos.getCenterBlockPosZ(pos) - z));
      int half = DhSectionPos.getBlockWidth(pos) / 2;
      return distance + half > fringe && distance - half <= Math.max(64 * 16, fringe + 32 * 16);
    }

    public double spreadScore(long pos, int phase) {
      return rankSpread(pos, phase, null, null);
    }

    // The tree needs both ranks for one position. DH's generation queue needs only one.
    private double rankSpread(long pos, int phaseOrIndex, Picks normal, Picks expansion) {
      int level = DhSectionPos.getDetailLevel(pos);
      int rx = DhSectionPos.getCenterBlockPosX(pos) - x;
      int rz = DhSectionPos.getCenterBlockPosZ(pos) - z;
      int distance = Math.max(Math.abs(rx), Math.abs(rz));
      int half = DhSectionPos.getBlockWidth(pos) / 2;
      int gap = Math.max(0, distance - half);
      int horizon = Math.max(64 * 16, fringe + 32 * 16);
      boolean near = level >= 6 && level <= 8 && distance + half > fringe
          && gap < Math.max(32 * 16, fringe + 16 * 16);
      boolean outer = level >= 7 && distance + half > horizon && gap >= fringe;
      double rank = score(rx, rz, distance, half, gap, level);
      double standard = near ? rank - 16384 : outer ? Math.min(rank, 8191) - 8192 : rank;
      double outward = outer ? Math.min(rank, 8191) - 32768 : standard;
      if (normal == null) return phaseOrIndex == 1 ? outward : standard;
      normal.offer(phaseOrIndex, standard);
      expansion.offer(phaseOrIndex, outward);
      return standard;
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
      return score(rx, rz, distance, half, gap, DhSectionPos.getDetailLevel(pos));
    }

    private double score(int rx, int rz, int distance, int half, int gap, int level) {
      // At most six chunks of forward bias. Never let a far corner displace the whole ring.
      double front = distance == 0 ? 0 : Math.clamp((rx * dx + rz * dz) / distance, 0., 1.);
      double score = gap - 96 * front;
      // DH 3.5's native surface path starts at section level 7. Favour compact tiles
      // intersecting the first band outside the normal render distance plus its two-chunk fringe.
      if (startup > 0
          && level >= 7
          && level <= 9
          && distance + half > fringe
          && gap <= fringe + 18 * 16) {
        double preview = Math.abs(distance - fringe - 64) + half - fringe - 384;
        score += startup * (preview - gap);
      }
      // After startup keep the nearest-gap turns. On the alternating
      // priority turns, favor missing forward tiles beyond vanilla coverage.
      if (startup == 0
          && front > .5
          && level >= 7
          && level <= 9
          && distance + half > fringe
          && gap <= fringe + 256) {
        score -= Math.min(320, fringe + 96) * front;
      }
      return score;
    }
  }
}
