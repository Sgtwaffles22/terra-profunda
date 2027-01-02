package testmod;

import terra.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class FrontierProbe {
  public static void verify(ServerLevel l) {
    var s = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    var p = new BlockPos.MutableBlockPos();
    var c = l.getChunk(16, 14, ChunkStatus.CARVERS, true);
    int open = 0, bridge = 0;
    for (int y = -849; y <= -739; y++) {
      boolean air = c.getBlockState(p.set(256, y, 232)).isAir();
      if (air) open++;
      if (!air && y >= -787 && y <= -779) bridge++;
    }
    System.out.println(
        "PROBE gallery void="
            + open
            + " bridge="
            + bridge
            + " top="
            + s.top()
            + " integrated="
            + s.integrated);
    if (open < 79 || bridge < 3) throw new AssertionError("gallery section");

    int plain = HadalOcean.basinFloor(s), trench = s.seaFloor();
    int[] n = new int[3];
    var climate = l.getChunkSource().randomState().sampler();
    for (int x = -8192; x <= 8192; x += 96)
      for (int z = -8192; z <= 8192; z += 96) {
        int y = HadalOcean.seabed(climate, x, z, s);
        if (y < trench) throw new AssertionError("depth");
        if (y > plain) continue;
        int k = y == plain ? 0 : y == trench ? 1 : 2;
        if (n[k]++ == 0) {
          var col = l.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
          System.out.println(
              "PROBE marine "
                  + k
                  + " "
                  + x
                  + " "
                  + y
                  + " "
                  + z
                  + " "
                  + col.getBlockState(p.set(x, y, z)));
          if (!col.getBlockState(p.set(x, y, z)).blocksMotion()
              || col.getBlockState(p.set(x, y + 1, z)).getFluidState().isEmpty())
            throw new AssertionError("submerged bed");
        }
      }
    System.out.println("PROBE basin trench walls " + java.util.Arrays.toString(n));
    for (int count : n) if (count == 0) throw new AssertionError("missing ocean relief");

    if (!s.integrated) throw new AssertionError("expected integrated Nether");
    var under = l.getChunk(0, 0, ChunkStatus.CARVERS, true);
    int lava = 0, bridgeBlocks = 0, vault = 0;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        if (under.getBlockState(p.set(x, -1952, z)).is(net.minecraft.world.level.block.Blocks.LAVA))
          lava++;
        for (int y = -1916; y <= -1903; y++)
          if (under.getBlockState(p.set(x, y, z)).blocksMotion()) bridgeBlocks++;
        for (int y = -1946; y <= -1924; y++)
          if (under.getBlockState(p.set(x, y, z)).isAir()) vault++;
      }
    System.out.println(
        "PROBE integrated lava=" + lava + " crossing=" + bridgeBlocks + " open=" + vault);
    if (lava < 32 || bridgeBlocks < 100 || vault < 1500) throw new AssertionError("rift");
    outer:
    for (int x = -16384; x <= 16384; x += 48)
      for (int z = -16384; z <= 16384; z += 48) {
        var q = s.mountains.profile(climate, x, z);
        if (!q.island()) continue;
        var island = l.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
        System.out.println(
            "PROBE volcanic island "
                + x
                + " "
                + q.bed()
                + " "
                + z
                + " "
                + island.getBlockState(p.set(x, q.bed(), z)));
        if (!island.getBlockState(p.set(x, q.bed(), z)).blocksMotion())
          throw new AssertionError("island");
        break outer;
      }
  }
}
