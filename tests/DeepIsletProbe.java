package testmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.*;
import terra.*;

/** Ascension with Large Oceans. Compare the 7.3.1 control with the same world in 7.3.2. */
public final class DeepIsletProbe {
  public static void verify(ServerLevel level) {
    var src = level.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) src.getGenerator();
    var strata = (Strata) gen.getBiomeSource();
    var state = src.randomState();
    int version = strata.options.generation();
    if (level.getSeed() != 6901414750796505798L || strata.size() == 0)
      throw new AssertionError("Wrong world");
    var slice = LevelHeightAccessor.create(48, 32);
    var pos = new BlockPos.MutableBlockPos();
    int dry = 0, land = 0, removed = 0, rim = 0, top = 0, shallowest = Integer.MIN_VALUE;
    int missing = 0, solid = 0, notOcean = 0, other = 0;
    var blocks = new java.util.TreeMap<String,Integer>();
    int sign = System.getenv("REVERSE") == null ? 1 : -1;
    for (int i = 0; i < 6; i++)
      for (int j = 0; j < 5; j++) {
        int cx = sign == 1 ? -32+i : -27-i, cz = sign == 1 ? 17+j : 21-j;
        var c = level.getChunk(cx, cz, ChunkStatus.FULL);
        for (int x = cx*16; x < cx*16+16; x++)
          for (int z = cz*16; z < cz*16+16; z++) {
            int h = gen.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,slice,state)-1;
            int bed = HadalOcean.seabed(state.sampler(),x,z,strata);
            boolean water = c.getBlockState(pos.set(x,62,z)).getFluidState().is(FluidTags.WATER);
            if (!water) dry++;
            if (h < 62) {
              if (version >= 14)
                for (int y = 63; y <= 79; y++)
                  if (!c.getBlockState(pos.set(x,y,z)).isAir()) other++;
              continue;
            }
            land++;
            if (x == -512 || x == -417 || z == 272 || z == 351) rim++;
            if (!OceanIslet.oceanAt(gen,state,x,z)) notOcean++;
            top = Math.max(top,h);
            shallowest = Math.max(shallowest,bed);
            if (OceanIslet.remove(gen,state,strata,x,z,h,bed)) removed++;
            if (!c.getBlockState(pos.set(x,bed,z)).blocksMotion()) missing++;
            if (version >= 14) {
              for (int y = bed+1; y <= 62; y++)
                if (c.getBlockState(pos.set(x,y,z)).blocksMotion()) solid++;
              for (int y = 63; y <= 79; y++)
                if (!c.getBlockState(pos.set(x,y,z)).isAir()) {
                  other++;
                  var b = c.getBlockState(pos);
                  if (other <= 5) System.out.println("PROBE leftover " + pos + " " + b + " h=" + h + " floor=" + c.getHeight(Heightmap.Types.OCEAN_FLOOR,x&15,z&15) + " refs=" + c.getAllReferences().keySet());
                  blocks.merge(b.getBlock()+"/"+y,1,Integer::sum);
                }
            }
          }
      }
    System.out.println("PROBE leftovers " + blocks);
    System.out.printf("PROBE islet version=%d native=%d top=%d shallowest=%d edge=%d nonOcean=%d removed=%d dry=%d missingBed=%d solids=%d above=%d%n",
        version,land,top,shallowest,rim,notOcean,removed,dry,missing,solid,other);
    if (land != 2339 || rim != 0 || notOcean != 0 || top > 76 || shallowest > -192
        || (version >= 14 ? (removed != land || dry != 0 || missing != 0 || solid != 0 || other != 0)
                        : (removed != 7 || dry != 2280)))
      throw new AssertionError("deep islet");
  }
}
