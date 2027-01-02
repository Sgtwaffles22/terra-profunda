package testmod;

import terra.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** Fresh seed-zero Ascension world. Check the full inlet course, including both banks. */
public final class RiverProbe {
  public static void verify(ServerLevel l) {
    var src = l.getChunkSource();
    var random = src.randomState();
    var c = random.sampler();
    var gen = src.getGenerator();
    var s = (Strata) gen.getBiomeSource();
    // Regress the jump where the river used to meet the original coastal cliff.
    for (int z : new int[] {882, 910, 928, 946, 962, 980, 1004}) {
      int prior = 0;
      for (int x = -762; x <= -592; x += 3) {
        int y = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, random);
        if (x != -762 && Math.abs(prior - y) > 32)
          throw new AssertionError("cliff seam near " + x + "," + z);
        prior = y;
      }
    }
    for (int peak : new int[] {500, 256})
      for (boolean falls : new boolean[] {true, false}) {
        boolean actual = peak == 500 && falls;
        var model =
            actual
                ? s.mountains
                : new Ascension(
                    new MountainOptions(peak, 100, 100, Math.min(peak - 30, 300), true, falls),
                    TerrainOptions.CURRENT);
        int count = 0, lips = 0, leaks = 0, gaps = 0, changed = 0;
        for (int x = -785; x < -555; x++)
          for (int z = 804; z < 1060; z++) {
            var p = model.profile(c, x, z);
            if (!p.outlet()) continue;
            count++;
            if (p.falling() > 0) lips++;
            for (var d : Direction.Plane.HORIZONTAL) {
              var n = model.profile(c, x + d.getStepX(), z + d.getStepZ());
              if (n.surface() == n.bed()) {
                if (n.bed() < p.surface() - 1) leaks++;
                if (actual && p.surface() > 63) {
                  var bank = new BlockPos(x + d.getStepX(), p.surface() - 1, z + d.getStepZ());
                  var b =
                      l.getChunk(bank.getX() >> 4, bank.getZ() >> 4, ChunkStatus.CARVERS, true)
                          .getBlockState(bank);
                  if (!b.blocksMotion() && leaks++ < 5)
                    System.out.println("PROBE exposed bank " + bank + " " + b);
                }
              }
            }
            if (!actual) continue;
            var chunk = l.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
            var pos = new BlockPos(x, p.surface(), z);
            var col = gen.getBaseColumn(x, z, l, random);
            if (gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, random)
                != p.surface() + 1) changed++;
            for (int y = p.bed(); y <= p.surface() + 1; y++) {
              var b = chunk.getBlockState(pos.atY(y));
              boolean ok =
                  y == p.bed()
                      ? b.blocksMotion()
                      : y > p.surface() ? b.isAir() : b.is(Blocks.WATER);
              if (!ok || b != col.getBlock(y)) {
                if (gaps++ < 4)
                  System.out.println(
                      "PROBE water mismatch "
                          + pos.atY(y)
                          + " "
                          + b
                          + " vs "
                          + col.getBlock(y)
                          + " profile "
                          + p);
                break;
              }
            }
          }
        System.out.println(
            "PROBE channel peak="
                + peak
                + " falls="
                + falls
                + " columns="
                + count
                + " lips="
                + lips
                + " leaks="
                + leaks
                + " blockMismatch="
                + gaps
                + " heightMismatch="
                + changed);
        if (count < 1000 || (lips > 0) != falls || leaks + gaps + changed > 0)
          throw new AssertionError("river section");
      }
  }
}
