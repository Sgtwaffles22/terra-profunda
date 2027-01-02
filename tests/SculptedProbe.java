package testmod;

import terra.*;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Run on the server thread of a fresh seed-zero Ascension world. */
public final class SculptedProbe {
  static void check(boolean value, String what) {
    if (!value) throw new AssertionError(what);
  }

  public static void verify(ServerLevel level) {
    var random = level.getChunkSource().randomState();
    var c = random.sampler();
    var gen = level.getChunkSource().getGenerator();
    var source = (Strata) gen.getBiomeSource();
    var model = source.mountains;
    var prior = new Ascension(source.options.mountains().orElseThrow(), 6);
    int changed = 0, notches = 0, peak = 0;
    long[] sums = new long[2];
    for (int pass = 0; pass < 2; pass++)
      for (int j = 0; j < 65536; j++) {
        int n = pass == 0 ? j : 65535 - j;
        int x = -5150 + (n & 255), z = 430 + (n >> 8);
        var q = model.profile(c, x, z);
        sums[pass] += (n + 1L) * q.hashCode();
        if (pass == 0) {
          if (q.bed() != prior.profile(c, x, z).bed()) changed++;
          peak = Math.max(peak, q.surface());
          check(q.bed() <= q.surface() && q.surface() <= 500, "peak range");
          if (q.archRoof() > 0) check(q.archRoof() <= q.bed() - 3, "missing roof");
        }
      }
    check(changed > 1000 && sums[0] == sums[1], "ridge or cache order");
    for (int x = -805; x <= -532; x++)
      for (int z = 800; z <= 1058; z++) {
        var q = model.profile(c, x, z);
        if (q.feature() == 11 && q.bank() && q.archRoof() > 0) {
          check(q.bed() >= q.archRoof() + 3, "cut bank cap");
          var at = new BlockPos(x, q.archFloor(), z);
          var col = gen.getBaseColumn(x, z, level, random);
          if (col.getBlock(q.archFloor()).isAir() && col.getBlock(q.archRoof()).blocksMotion()) {
            if (notches == 0) {
              var chunk = level.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
              check(
                  chunk.getBlockState(at).isAir()
                      && chunk.getBlockState(at.atY(q.archRoof())).blocksMotion(),
                  "playable notch");
            }
            notches++;
          }
        }
      }
    System.out.println(
        "PROBE changed ridge heights="
            + changed
            + " peak="
            + peak
            + " dry bank recesses="
            + notches
            + " reverse order matched");
    check(notches > 0, "missing cut banks");
    bridge(level);
  }

  static void bridge(ServerLevel level) {
    // Seed zero, chamber (256,256). Pathfind across the deck, not the chamber floor.
    int x0 = 286, z0 = 210, y0 = -1074, w = 27, h = 22, d = 93;
    boolean[] rock = new boolean[w * h * d];
    var p = new BlockPos.MutableBlockPos();
    int span = 0;
    for (int z = 0; z < d; z++)
      for (int x = 0; x < w; x++) {
        var c = level.getChunk((x0 + x) >> 4, (z0 + z) >> 4, ChunkStatus.CARVERS, true);
        boolean slab = false;
        for (int y = 0; y < h; y++) {
          boolean solid = c.getBlockState(p.set(x0 + x, y0 + y, z0 + z)).blocksMotion();
          rock[x + w * (y + h * z)] = solid;
          if (y > 5 && y < 19 && solid) slab = true;
        }
        if (slab && !rock[x + w * h * z] && !rock[x + w * (h - 1 + h * z)] && Math.abs(z - 46) < 22)
          span++;
      }
    var todo = new ArrayDeque<Integer>();
    for (int y = 0; y < h; y++)
      for (int x = 6; x <= 20; x++) {
        int start = x + w * (y + 3 * h);
        if (rock[start]) {
          todo.add(start);
          rock[start] = false;
        }
      }
    int far = 0;
    int[] delta = {1, -1, w, -w, w * h, -w * h};
    while (!todo.isEmpty()) {
      int a = todo.removeFirst();
      far = Math.max(far, a / (w * h));
      for (int step : delta) {
        int b = a + step;
        if (b < 0 || b >= rock.length || !rock[b]) continue;
        if (Math.abs(b % w - a % w)
                + Math.abs(b / w % h - a / w % h)
                + Math.abs(b / (w * h) - a / (w * h))
            != 1) continue;
        rock[b] = false;
        todo.add(b);
      }
    }
    System.out.println("PROBE bridge deck over air=" + span + " connected reach=" + (far - 3));
    check(span >= 120 && far >= 89, "stone bridge disconnected");
  }
}
