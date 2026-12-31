package descenthorizons;

import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import java.util.List;

/** One outstanding edge candidate per retrieval worker. No chunks or futures are retained. */
public final class EdgeRecovery {
  private long candidate, since;
  private int cx, cz, radius;
  private boolean tracking, eligible;

  public void reset() {
    tracking = eligible = false;
  }

  // A level-10 tile covers 64 by 64 chunks. Require an actual intersection
  // with the outer quarter of the circle, including when the focus is negative.
  static boolean edge(long pos, int x, int z, int radius) {
    if (radius < 128 || DhSectionPos.getDetailLevel(pos) != 10) return false;
    long dx = (DhSectionPos.getMinCornerBlockX(pos) >> 4) - (long) x;
    long dz = (DhSectionPos.getMinCornerBlockZ(pos) >> 4) - (long) z;
    long nx = Math.max(0, Math.max(dx, -dx - 63));
    long nz = Math.max(0, Math.max(dz, -dz - 63));
    long fx = Math.max(Math.abs(dx), Math.abs(dx + 63));
    long fz = Math.max(Math.abs(dz), Math.abs(dz + 63));
    long r = radius;
    return nx * nx + nz * nz <= r * r && fx * fx + fz * fz >= (3*r/4) * (3*r/4);
  }

  public void observe(List<Long> missing, DhBlockPos2D focus, int distance, long now) {
    int x = focus.x >> 4, z = focus.z >> 4;
    if (tracking && x == cx && z == cz && radius == distance && missing.contains(candidate)) {
      eligible = now - since >= 15_000_000_000L;
      return;
    }
    reset();
    if (distance < 128) return;
    for (long pos : missing) {
      if (!edge(pos, x, z, distance)) continue;
      candidate = pos;
      since = now;
      radius = distance;
      cx = x;
      cz = z;
      tracking = true;
      return;
    }
  }

  public boolean permits(long pos, int distance) {
    return eligible && candidate == pos && radius == distance;
  }
}
