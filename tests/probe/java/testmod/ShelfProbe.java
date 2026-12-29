package testmod;

import static testmod.Probe.require;

import descent.HadalOcean;
import descent.Strata;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** Regression for a submerged overhang at the north edge of a shelf chunk. */
final class ShelfProbe {
  static void check(ServerLevel level) {
    var source = (Strata) level.getChunkSource().getGenerator().getBiomeSource();
    var climate = level.getChunkSource().randomState().sampler();
    var p = new BlockPos(200, 30, 960);
    require(source.flatOceans && HadalOcean.seabed(climate, 200, 960, source) == 40,
        "expected the large-ocean shelf fixture");
    for (var stage : new ChunkStatus[] {ChunkStatus.CARVERS, ChunkStatus.FULL}) {
      var chunk = level.getChunk(12, 60, stage);
      var map = chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES)
          ? Heightmap.Types.OCEAN_FLOOR : Heightmap.Types.OCEAN_FLOOR_WG;
      require(chunk.getHeight(map, 8, 0) == p.getY(), "shelf heightmap " + stage);
      require(chunk.getBlockState(p).blocksMotion(), "missing natural seabed " + stage);
      for (int y = 31; y <= 62; y++)
        require(chunk.getFluidState(p.atY(y)).is(FluidTags.WATER), "shelf air gap " + stage + " Y " + y);
      require(chunk.getFluidState(p.atY(27)).is(FluidTags.WATER), "buried aquifer filled " + stage);
    }
    System.out.println("PROBE flooded shelf Y 31-62 with intact bed and buried aquifer");
  }
}
