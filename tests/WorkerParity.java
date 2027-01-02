package testmod;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.block.state.BlockState;
import terra.Strata;

/** Stable comparison before feature placement plus overlapping, deliberately reordered surveys. */
public class WorkerParity {
  public static void verify(ServerLevel l) throws Exception {
    var s=(Strata)l.getChunkSource().getGenerator().getBiomeSource();
    var climate=l.getChunkSource().randomState().sampler();
    int[][] sites={{-653,-2136},{-3056,-1120},{5616,6496}};
    var sha=MessageDigest.getInstance("SHA-256");
    var keys=new IdentityHashMap<BlockState,byte[]>();
    long biomes=1;
    for(var site:sites) {
      for(int i=-1;i<=1;i++)for(int k=-1;k<=1;k++) {
        var c=l.getChunk((site[0]>>4)+i,(site[1]>>4)+k,ChunkStatus.CARVERS,true);
        for(var section:c.getSections()) {
          for(int y=0;y<16;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++)
            sha.update(keys.computeIfAbsent(section.getBlockState(x,y,z),
              b->(b.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
          for(int y=0;y<4;y++)for(int z=0;z<4;z++)for(int x=0;x<4;x++)
            biomes=31*biomes+section.getNoiseBiome(x,y,z).unwrapKey().orElseThrow().location().toString().hashCode();
        }
      }
    }
    var expected=new int[3*16384];
    for(int i=0;i<expected.length;i++) {
      int[] site=sites[i>>14];
      expected[i]=s.mountains.profile(climate,site[0]+(i&127)-64,site[1]+((i>>7)&127)-64).hashCode();
    }
    try(var pool=Executors.newFixedThreadPool(4)){
      var list=new ArrayList<Future<?>>();
      for(int a=0;a<4;a++){
        int start=a;
        list.add(pool.submit(()->{
          for(int n=0;n<expected.length;n++){
            int i=(start*1009 + n*(start*2+1))&16383;
            i+=((n/16384+start)%3)*16384;
            int[] site=sites[i>>14];
            if(expected[i]!=s.mountains.profile(climate,site[0]+(i&127)-64,site[1]+((i>>7)&127)-64).hashCode())
              throw new AssertionError("worker disagreement at "+i);
          }
        }));
      }
      for(var f:list)f.get();
    }
    System.out.println("PROBE parity "+HexFormat.of().formatHex(sha.digest())+" "+biomes+" "+Arrays.hashCode(expected));
  }
}
