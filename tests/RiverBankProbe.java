package testmod;

import terra.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** The original 5.0.8 riverbank, Ascension with Large Oceans. */
public final class RiverBankProbe {
  public static void verify(ServerLevel l) {
    if (l.getSeed() != -8251797806874049641L) throw new AssertionError("river seed");
    var state = l.getChunkSource().randomState();
    var c = state.sampler();
    var gen = l.getChunkSource().getGenerator();
    var model = ((Strata) gen.getBiomeSource()).mountains;
    int covered = 0, wet = 0, max = 0;

    for (int cx = 24; cx <= 30; cx++)
      for (int cz = 13; cz <= 17; cz++) {
        var chunk = l.getChunk(cx, cz);
        var pos = new BlockPos.MutableBlockPos();
        for (int x = cx * 16; x < cx * 16 + 16; x++)
          for (int z = cz * 16; z < cz * 16 + 16; z++) {
            if (chunk.getBlockState(pos.set(x, 62, z)).getFluidState().isEmpty()) continue;
            wet++;
            if (chunk.getBlockState(pos.set(x, 63, z)).blocksMotion()) {
              if (covered < 32)
                System.out.println("PROBE material " + pos + " " + chunk.getBlockState(pos));
              covered++;
              max = Math.max(max, model.surface(c, x, z));
            }
          }
      }
    System.out.println("PROBE wet=" + wet + " covered=" + covered + " max=" + max);

    if (covered != 16 || wet != 6319 || max > 63) throw new AssertionError("unexpected waterline");
    BlockPos bank = new BlockPos(438, 62, 238);
    if (!l.getBlockState(bank).is(Blocks.WATER)
        || !l.getBlockState(bank.above()).isAir()
        || !l.getBlockState(bank.above(2)).isAir()) throw new AssertionError("channel capped");
    int checks = 0;
    for (int z = 216; z <= 338; z += 2) {
      int x = 438;
      var col = gen.getBaseColumn(x, z, l, state);
      if (!col.getBlock(62).is(Blocks.WATER)) continue;
      checks++;
      int surface = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, state);
      int bed = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, l, state);
      if (!col.getBlock(63).isAir() || surface != 63 || bed >= 63 || model.surface(c, x, z) > 63)
        throw new AssertionError("river height mismatch " + x + " " + z);
    }
    if (checks < 30) throw new AssertionError("missing river");
    System.out.println("PROBE open channel checks=" + checks);
  }
}
