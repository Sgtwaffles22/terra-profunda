package testmod;

import java.security.MessageDigest;
import java.util.HexFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import terra.Strata;

/** Compare identical new-world routes. Full chunk requests isolate destination loading, without a network player. */
public class ServerRoute {
  public static void run(ServerLevel level) throws Exception {
    var s=level.getServer();
    var stack=s.createCommandSourceStack().withLevel(level).withPermission(2)
        .withPosition(new Vec3(-652.5,104,-2135.5));
    var strata=(Strata)level.getChunkSource().getGenerator().getBiomeSource();
    var climate=level.getChunkSource().randomState().sampler();
    long fp=1;
    var digest=MessageDigest.getInstance("SHA-256");
    var names=new java.util.IdentityHashMap<net.minecraft.world.level.block.state.BlockState,byte[]>();
    for(int[] site:new int[][]{{-653,-2136},{-3056,-1120},{5616,6496}}) {
      int x=site[0],z=site[1];
      long t=System.nanoTime();
      var c=level.getChunk(x>>4,z>>4);
      long mid=System.nanoTime();
      if(c!=level.getChunk(x>>4,z>>4))throw new AssertionError("repeat");
      long end=System.nanoTime();
      System.out.printf("PROBE request %d %d coldMs=%.2f loadedMs=%.3f%n",x,z,(mid-t)*1e-6,(end-mid)*1e-6);
      var dump=System.getenv("SNAP");
      try (var writer=dump==null?null:new java.io.BufferedOutputStream(new java.util.zip.GZIPOutputStream(
          new java.io.FileOutputStream(dump+"-"+x+".gz")))) {
      for(var sec:c.getSections()) {
        for(int dy=0;dy<16;dy++)for(int dz=0;dz<16;dz++)for(int dx=0;dx<16;dx++)
        {
          var value=names.computeIfAbsent(sec.getBlockState(dx,dy,dz),
            b->(b.toString()+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
          digest.update(value);
          if(writer!=null) writer.write(value);
        }
        for(int dy=0;dy<4;dy++)for(int dz=0;dz<4;dz++)for(int dx=0;dx<4;dx++)
          fp=fp*31+sec.getNoiseBiome(dx,dy,dz).unwrapKey().orElseThrow().location().toString().hashCode();
      }
      }
      if(x==-653) {
        t=System.nanoTime();
        int distance=s.getCommands().getDispatcher().execute("locate biome terra:high_peaks",stack);
        System.out.printf("PROBE synchronous distance=%d ms=%.2f%n",distance,(System.nanoTime()-t)*1e-6);
      }
      for(int i=x-64;i<x+64;i++)for(int k=z-64;k<z+64;k++)
        fp=31*fp+strata.mountains.profile(climate,i,k).hashCode();
    }
    System.out.println("PROBE fingerprint "+fp+" "+HexFormat.of().formatHex(digest.digest()));
  }
}
