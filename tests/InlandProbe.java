package testmod;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import terra.*;

/** Compare identical climate samples in the saved and inland profiles, then load a summit. */
public final class InlandProbe {
  public static void verify(ServerLevel level) throws Exception {
    var generator = level.getChunkSource().getGenerator();
    var state = level.getChunkSource().randomState();
    var climate = state.sampler();
    var s = (Strata) generator.getBiomeSource();
    var current = s.mountains;
    var previous = new Ascension(s.options.mountains().orElseThrow(), 14);
    if (level.getSeed()!=-5502766999847365717L || current.generation != 15 ||
        s.possibleBiomes().stream().noneMatch(b -> b.is(Strata.HIGH_PEAKS)))
      throw new AssertionError("High Peaks missing in new world");
    int peak=0,px=0,pz=0, count=0, wet=0,oldWater=0,newWater=0,oldTall=0,newTall=0;
    int oldMax=0,newMax=0,oldNear=0,newNear=0, near=0, summit=0;
    for (int[] center : new int[][]{{5600,6464},{432,640},{-1008,672},{-1600,-5248},{2304,288}}) {
      for (int z=center[1]-640;z<=center[1]+640;z+=16)
        for (int x=center[0]-640;x<=center[0]+640;x+=16) {
          var p=current.profile(climate,x,z);
          int h=p.surface(), old=previous.surface(climate,x,z);
          if (h>500) throw new AssertionError("height");
          if (h>peak) {peak=h;px=x;pz=z;}
          if (old >= 256) oldTall++;
          if (h >= 256) newTall++;
          count++;
          var b=s.getNoiseBiome(x>>2,15,z>>2,climate);
          if (b.is(Strata.HIGH_PEAKS)) throw new AssertionError("ocean replaced");
          if (b.is(BiomeTags.IS_RIVER)||b.is(BiomeTags.IS_OCEAN)) {
            wet++;
            if (old>80) oldWater++;
            if (h>80) newWater++;
          }
          if (h>63 || old>63) {
            for (int d=0;d<4;d++) {
              var bank=s.getNoiseBiome((x>>2)+(d==0?12:d==1?-12:0),15,
                  (z>>2)+(d==2?12:d==3?-12:0),climate);
              if (!bank.is(BiomeTags.IS_RIVER)&&!bank.is(BiomeTags.IS_OCEAN)) continue;
              near++;
              oldMax=Math.max(oldMax,old);
              newMax=Math.max(newMax,h);
              if (old>90) oldNear++;
              if (h>90) newNear++;
              break;
            }
          }
          if (s.getNoiseBiome(x>>2,Math.max(63,h)>>2,z>>2,climate).is(Strata.HIGH_PEAKS)) {
            summit++;
            if (h<256 || h<p.snow() || p.bank() || p.bed()!=h)
              throw new AssertionError("bad summit biome");
          }
        }
    }
    System.out.printf("PROBE inland size=%d count=%d wet=%d highWet=%d->%d near=%d highNear=%d->%d maxNear=%d->%d tall=%d->%d peaks=%d top=%d,%d,%d%n",
        s.size(),count,wet,oldWater,newWater,near,oldNear,newNear,oldMax,newMax,oldTall,newTall,summit,px,peak,pz);
    if (newWater>oldWater || newNear>oldNear || summit==0 || peak<360) throw new AssertionError("range");
    var chunk=level.getChunk(px>>4,pz>>4);
    var pos=new BlockPos(px,peak,pz);
    int actual=chunk.getHeight(Heightmap.Types.WORLD_SURFACE,px&15,pz&15);
    var biome=level.getBiome(pos);
    System.out.println("PROBE loaded " + pos + " top=" + actual + " biome="+biome.unwrapKey().get().location());
    if (!biome.is(Strata.HIGH_PEAKS) || !biome.is(BiomeTags.IS_MOUNTAIN) ||
        Math.abs(peak-actual)>2 || !level.getBlockState(pos.below()).blocksMotion())
      throw new AssertionError("summit mismatch");
    var server=level.getServer();
    var source=server.createCommandSourceStack().withLevel(level).withPermission(2)
        .withPosition(new Vec3(px+384,peak-10,pz));
    int locate=server.getCommands().getDispatcher().execute("terra locate biome terra:high_peaks",source);
    System.out.println("PROBE locate distance="+locate);
    if (locate <= 0) throw new AssertionError("summit locate");
  }
}
