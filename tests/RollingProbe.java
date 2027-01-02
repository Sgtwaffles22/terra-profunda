package testmod;

import terra.Ascension;
import terra.Strata;
import net.minecraft.server.level.ServerLevel;

/** Compare a known steep 640-block river valley with the same settings from 6.1.0. */
public final class RollingProbe {
  private RollingProbe() {}

  public static void verify(ServerLevel level, int centerX, int centerZ) {
    var source = level.getChunkSource();
    var climate = source.randomState().sampler();
    var strata = (Strata) source.getGenerator().getBiomeSource();
    var current = strata.mountains;
    if (current.generation != 11) throw new AssertionError("expected rolling generation");
    var prior = new Ascension(strata.options.mountains().orElseThrow(), 7);
    var saved = new Ascension(strata.options.mountains().orElseThrow(), 9);
    var highlands = new Ascension(strata.options.mountains().orElseThrow(), 10);
    long signature = 0, savedHighlands = 0;
    int[] steep = new int[2];
    int peak = 0, low = 0;
    int[] row = new int[320];
    for (int pass = 0; pass < 2; pass++) {
      var model = pass == 0 ? prior : current;
      for (int j = 0; j < 320; j++) {
        int west = 0, northWest = 0;
        for (int i = 0; i < 320; i++) {
          int x = centerX - 320 + i * 2, z = centerZ - 320 + j * 2;
          int height = Math.max(63, model.surface(climate, x, z));
          if (i > 0 && j > 0
              && Math.max(Math.abs(northWest - west), Math.abs(northWest - row[i])) > 10)
            steep[pass]++;
          northWest = row[i];
          row[i] = west = height;
          if (pass == 1) {
            var archived = saved.profile(climate, x, z);
            signature = 31 * (31 * signature + archived.surface()) + archived.feature();
            var original = highlands.profile(climate, x, z);
            savedHighlands = 31 * (31 * savedHighlands + original.surface()) + original.feature();
            peak = Math.max(peak, height);
            if (height <= 68) low++;
          }
        }
      }
    }
    System.out.println("PROBE rolling steps " + steep[0] + " -> " + steep[1] + " peak " + peak);
    if (level.getSeed() == 8701097335672406833L && centerX == 448 && centerZ == 992
        && strata.size() == 1 && (signature != 0x654c30544b84fbcdL
            || savedHighlands != 0x3eed949da8cae4acL || steep[1] != 0))
      throw new AssertionError("archived 6.1.2 / 6.2.0 valley or Rolling slope regression");
    if (steep[0] < 1000 || steep[1] * 20 > steep[0] || low < 1000 || peak < 200 || peak > 500)
      throw new AssertionError("check fixture, slopes, river corridor and mountain relief");
  }
}
