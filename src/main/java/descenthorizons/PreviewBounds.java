package descenthorizons;

import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import java.util.ArrayList;

/** Cull only the temporary work list. DH keeps ownership of missing and queued positions. */
public final class PreviewBounds {
  private PreviewBounds() {}

  private static boolean outside(long x, long z, long span, DhBlockPos2D center, long limit) {
    long dx = x - (center.x >> 4), dz = z - (center.z >> 4);
    long nx = Math.max(0, Math.max(dx, -dx - span));
    long nz = Math.max(0, Math.max(dz, -dz - span));
    return nx * nx + nz * nz > limit;
  }

  public static void trim(ArrayList<Long> work, DhBlockPos2D camera, DhBlockPos2D focus, int radius) {
    if (camera == null || focus == null || radius < 128 || work.isEmpty()) return;
    // Keep a two-chunk guard for fractional positions and mesh seams. Keep
    // every tile touching either circle, even if its center is out of range.
    long limit = (radius + 2L) * (radius + 2L);
    int kept = 0, size = work.size();
    for (int i = 0; i < size; ++i) {
      Long item = work.get(i);
      long pos = item;
      int level = DhSectionPos.getDetailLevel(pos);
      if (level >= 9 && level <= 10) {
        long span = (1L << (level - 4)) - 1;
        int x = DhSectionPos.getMinCornerBlockX(pos) >> 4;
        int z = DhSectionPos.getMinCornerBlockZ(pos) >> 4;
        if (outside(x, z, span, camera, limit) && outside(x, z, span, focus, limit)) continue;
      }
      if (kept != i) work.set(kept, item);
      ++kept;
    }
    for (int i = size - 1; i >= kept; --i) work.remove(i);
  }
}
