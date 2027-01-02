package testmod;

import terra.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

public final class PlanetProbe {
  static void check(boolean ok, String msg) {
    if (!ok) throw new AssertionError(msg);
  }

  public static void verify(ServerLevel l) {
    var src = l.getChunkSource();
    var state = src.randomState();
    var climate = state.sampler();
    var gen = src.getGenerator();
    var s = (Strata) gen.getBiomeSource();
    var m = s.mountains;
    check(
        s.options.generation() == TerrainOptions.CURRENT && m.generation == TerrainOptions.CURRENT,
        "settings");
    int[] count = new int[28];
    BlockPos[] found = new BlockPos[28];
    int max = 0;
    for (int z = -10560; z <= 10560; z += 24)
      for (int x = -10560; x <= 10560; x += 24) {
        var p = m.profile(climate, x, z);
        max = Math.max(max, p.surface());
        int f = p.feature();
        count[f]++;
        if (f > 0
            && (found[f] == null
                || Math.abs(x) + Math.abs(z)
                    < Math.abs(found[f].getX()) + Math.abs(found[f].getZ())))
          found[f] = new BlockPos(x, p.bed(), z);
      }
    System.out.println(
        "PROBE 6.1 distribution " + java.util.Arrays.toString(count) + " summit " + max);
    check(max >= 480 && max <= 500, "summits");
    for (int i : new int[] {26, 27}) {
      BlockPos pt = found[i];
      check(pt != null, "missing " + i);
      int x = pt.getX(), z = pt.getZ();
      var p = m.profile(climate, x, z);
      System.out.println("PROBE landmark " + pt + " " + p);
      var col = l.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
      System.out.println(
          "PROBE actual " + col.getBlockState(pt) + " above " + col.getBlockState(pt.above()));
      if (i == 26) {
        int wet = 0, falls = 0, leaks = 0, coast = 0;
        for (int a = x - 168; a <= x + 168; a++)
          for (int b = z - 168; b <= z + 168; b++) {
            var q = m.profile(climate, a, b);
            if (!q.outlet()) continue;
            wet++;
            for (var dir : Direction.Plane.HORIZONTAL) {
              var n = m.profile(climate, a + dir.getStepX(), b + dir.getStepZ());
              if (n.inlet()) coast++;
              if (n.outlet() && n.surface() < q.surface() - 5) falls++;
              if (n.surface() == n.bed() && n.bed() < q.surface() - 1) {
                if (leaks++ < 2)
                  System.out.println("PROBE leak " + a + " " + b + " " + n + " " + q);
              }
            }
          }
        System.out.println(
            "PROBE watershed wet "
                + wet
                + " falls "
                + falls
                + " marine edges "
                + coast
                + " leaks "
                + leaks);
        check(wet > 200 && falls > 0 && coast > 0 && leaks == 0, "watershed");
        check(col.getBlockState(pt.above()).is(Blocks.WATER), "no water");
        check(
            gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, state) == p.surface() + 1,
            "height");
      }
    }

    int[] n = new int[6];
    var pos = new BlockPos.MutableBlockPos();
    for (int[] ctr :
        new int[][] {{-768, -256}, {-256, -256}, {256, 256}, {256, -256}, {-768, -768}}) {
      for (int i = -1; i <= 1; i++)
        for (int k = -1; k <= 1; k++) {
          int x0 = ctr[0] + 16 * i, z0 = ctr[1] + 16 * k;
          var chunk = l.getChunk(x0 >> 4, z0 >> 4, ChunkStatus.CARVERS, true);
          for (int x = x0; x < x0 + 16; x++)
            for (int z = z0; z < z0 + 16; z++)
              for (int y = -1094; y < -1010; y++) {
                var b = chunk.getBlockState(pos.set(x, y, z));
                if (b.is(Blocks.WATER)) n[y <= -1088 ? 0 : 1]++;
                if (b.is(Blocks.DARK_OAK_LOG)) n[2]++;
                if (b.is(Blocks.AMETHYST_BLOCK)) n[3]++;
              }
        }
      System.out.println(
          "PROBE chambers "
              + java.util.Arrays.toString(ctr)
              + " cumulative "
              + java.util.Arrays.toString(n));
    }
    for (int k = -22; k <= 23; k++) {
      int z0 = k * 16, x0 = 16 * (int) Math.floor(2 * Math.sin(z0 * .012));
      var chunk = l.getChunk(x0 >> 4, k, ChunkStatus.CARVERS, true);
      for (int x = x0; x < x0 + 16; x++)
        for (int z = z0; z < z0 + 16; z++)
          for (int y = -1951; y < -1830; y++) {
            var b = chunk.getBlockState(pos.set(x, y, z));
            if (b.is(Blocks.OBSIDIAN)) n[4]++;
            if (b.is(Blocks.LAVA)
                && b.getFluidState().getAmount() == 8
                && !b.getFluidState().isSource()
                && n[5]++ == 0) System.out.println("PROBE lava " + pos);
          }
    }
    System.out.println(
        "PROBE pool waterfall logs crystal obsidian lava " + java.util.Arrays.toString(n));
    for (int each : n) check(each > 0, "empty feature " + java.util.Arrays.toString(n));
  }
}
