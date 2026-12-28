package testmod;

import static testmod.Probe.require;

import descent.HadalOcean;
import descent.Strata;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Fixed grid to compare world types without generating hundreds of thousands of chunks. */
final class OceanSurvey {
  static void run(ServerLevel level) {
    var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
    var source = (Strata) generator.getBiomeSource();
    var settings = source.oceanSettings(generator.generatorSettings().value());
    int ocean = 0, deep = 0, trenches = 0, peaks = 0;
    for (long seed : new long[] {0, 1, 42, 12345, 8675309}) {
      var sampler =
          RandomState.create(settings, level.registryAccess().lookupOrThrow(Registries.NOISE), seed)
              .sampler();
      int wet = 0, basin = 0;
      for (int start = -8192; start < 8192; start += 2048)
        for (int z = -8192; z < 8192; z += 64)
          for (int x = start; x < start + 2048; x += 64) {
            if (!source.getNoiseBiome(x >> 2, 15, z >> 2, sampler).is(BiomeTags.IS_OCEAN)) continue;
            wet++;
            double d = HadalOcean.offshore(sampler, x, z);
            int y = HadalOcean.floor(sampler, x, z);
            require(y >= HadalOcean.FLOOR && (d > 100 || y == 63), "coastline or floor limit");
            if (y <= -738) basin++;
            if (y <= -1700) trenches++;
            if (d >= 448 && y > -400) peaks++;
          }
      require(basin > wet / 20, "deep water too scarce");
      System.out.println("PROBE seed " + seed + " ocean=" + wet + " depth>=800 " + basin);
      ocean += wet;
      deep += basin;
    }
    System.out.println(
        "PROBE predicted ocean="
            + ocean
            + " depth>=800 "
            + deep
            + " trenches="
            + trenches
            + " peaks="
            + peaks);
    require(trenches > 0 && peaks > 0, "no open ocean features");
    if (source.oceanShape.isPresent()) require(deep > ocean / 3, "large oceans too shallow");
    else require(deep < ocean / 4, "standard oceans lost their shelves");
  }
}
