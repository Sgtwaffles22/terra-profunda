package testmod;

import static testmod.Probe.require;

import descent.HadalOcean;
import descent.Strata;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

final class IslandProbe {
  static void check(ServerLevel level) {
    checkSite(level, 54, 664, 66, 676, false);
    // A low 112-column patch 18 blocks long, straddling a trench slope and two chunk borders.
    checkSite(level, -121, 240, -107, 257, true);
  }

  private static void checkSite(
      ServerLevel level, int x0, int z0, int x1, int z1, boolean slope) {
    var source = (Strata) level.getChunkSource().getGenerator().getBiomeSource();
    var climate = level.getChunkSource().randomState().sampler();
    int low = 63, high = level.getMinBuildHeight();
    var p = new BlockPos.MutableBlockPos();
    for (var stage : new ChunkStatus[] {ChunkStatus.CARVERS, ChunkStatus.FULL}) {
      for (int x = x1; x >= x0; x--)
        for (int z = z0; z <= z1; z++) {
          var chunk = level.getChunk(x >> 4, z >> 4, stage);
          boolean full = chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES);
          var map = full ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.OCEAN_FLOOR_WG;
          int bed = chunk.getHeight(map, x & 15, z & 15);
          int planned = slope ? HadalOcean.seabed(climate, x, z, source) : -1028;
          require(bed == planned,
              "islet floor " + stage + " " + x + "," + z + " Y " + bed + " expected " + planned);
          low = Math.min(low, bed);
          high = Math.max(high, bed);
          require(chunk.getBlockState(p.set(x, 63, z)).isAir(), "islet cap " + p);
          require(chunk.getBlockState(p.setY(bed)).blocksMotion(), "islet floor missing " + p);
          for (int y = bed + 1; y <= 62; y++)
            if (!chunk.getFluidState(p.setY(y)).is(FluidTags.WATER))
              throw new AssertionError("islet gap " + stage + " " + p);
        }
    }
    if (slope) require(high < -1028 && high - low > 200, "expected a deep trench slope");
    System.out.println("PROBE " + ((x1 - x0 + 1) * (z1 - z0 + 1))
        + " ocean columns in four chunks, complete water to Y " + low + ".." + high);
  }
}
