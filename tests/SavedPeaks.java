package testmod;

import net.minecraft.server.level.ServerLevel;
import terra.Strata;

/** Use the Ascension Large Oceans generation-14 preset in both 7.3.2 and 7.4.0. */
public final class SavedPeaks {
  public static void verify(ServerLevel l) {
    var src = l.getChunkSource();
    var c = src.randomState().sampler();
    var s = (Strata)src.getGenerator().getBiomeSource();
    if (s.options.generation() != 14 || s.possibleBiomes().stream()
        .anyMatch(b -> b.unwrapKey().orElseThrow().location().toString().equals("terra:high_peaks")))
      throw new AssertionError("saved biome selection changed");
    long h = 1;
    int n = 0;
    for (int[] site : new int[][]{{5600,6464},{-1008,672},{2304,288}}) {
      for (int dx = -256; dx < 256; dx+=8)
        for (int dz = -256; dz < 256; dz+=8) {
          int x=site[0]+dx, z=site[1]+dz;
          var p=s.mountains.profile(c,x,z);
          h=h*31+p.hashCode();
          for (int y : new int[]{-1900,-350,60,Math.max(64,p.bed()),400}) {
            h=h*31+s.getNoiseBiome(x>>2,y>>2,z>>2,c).unwrapKey().orElseThrow().location().toString().hashCode();
            n++;
          }
        }
    }
    System.out.println("PROBE saved14 samples="+n+" fingerprint="+h);
  }
}
