package testmod;

import descent.Strata;
import descent.Terrain;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Times only biome assignment and deep terrain, outside the parallel spawn generation pass. */
final class GenerationBenchmark {
  static void run(ServerLevel level) {
    var source = (Strata) level.getChunkSource().getGenerator().getBiomeSource();
    var generator = level.getChunkSource().getGenerator();
    var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
    long[] biomeTimes = new long[96], terrainTimes = new long[96], totalTimes = new long[96];
    long fingerprint = 1;
    for (int i = -32; i < biomeTimes.length; i++) {
      var pos = new ChunkPos(i * 17 - 503, 218 - 13 * i);
      var c = new ProtoChunk(pos, UpgradeData.EMPTY, level, biomes, null);
      // Prepare the noise cache without pulling neighboring structure chunks into the benchmark.
      var settings = ((NoiseBasedChunkGenerator) generator).generatorSettings().value();
      var water = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
      c.getOrCreateNoiseChunk(
          chunk ->
              NoiseChunk.forChunk(
                  chunk,
                  level.getChunkSource().randomState(),
                  Beardifier.forStructuresInChunk(level.structureManager(), new ChunkPos(0, 0)),
                  settings,
                  (x, y, z) -> water,
                  Blender.empty()));
      long start = System.nanoTime();
      var task =
          generator.createBiomes(
              level.getChunkSource().randomState(), Blender.empty(), level.structureManager(), c);
      task.join();
      c.setPersistedStatus(ChunkStatus.BIOMES);
      long middle = System.nanoTime();
      Terrain.build(c, level.getSeed(), level.structureManager(), level.registryAccess(), source);
      long end = System.nanoTime();
      if (i < 0) continue;
      biomeTimes[i] = middle - start;
      terrainTimes[i] = end - middle;
      totalTimes[i] = end - start;
      // Outside timed code. Include every block state, biome and section ticking flag.
      for (var section : c.getSections()) {
        fingerprint =
            fingerprint * 31
                + (section.hasOnlyAir() ? 1 : 0)
                + (section.isRandomlyTickingBlocks() ? 2 : 0)
                + (section.isRandomlyTickingFluids() ? 4 : 0);
        for (int j = 0; j < 64; j++)
          fingerprint =
              fingerprint * 31
                  + biomes.getId(section.getNoiseBiome(j & 3, j >> 4, (j >> 2) & 3).value());
        for (int j = 0; j < 4096; j++)
          fingerprint =
              fingerprint * 31 + Block.getId(section.getBlockState(j & 15, j >> 8, (j >> 4) & 15));
      }
    }
    System.out.printf(
        Locale.ROOT,
        "PROBE benchmark n=%d median ms/chunk biomes %.3f terrain %.3f combined %.3f p90 %.3f"
            + " fingerprint %016x%n",
        biomeTimes.length,
        median(biomeTimes),
        median(terrainTimes),
        median(totalTimes),
        totalTimes[86] / 1e6,
        fingerprint);
  }

  private static double median(long[] times) {
    Arrays.sort(times);
    return (times[47] + times[48]) / 2e6;
  }
}
