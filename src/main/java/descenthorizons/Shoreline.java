package descenthorizons;

import descent.DistantWork;
import net.minecraft.data.worldgen.Carvers;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.carver.CarvingContext;
import net.minecraft.world.level.levelgen.carver.WorldCarver;

/** Replay vanilla's missing cave mouths before the DH scratch ocean is filled. */
public final class Shoreline {
  private Shoreline() {}

  private static boolean mixed(ChunkAccess chunk, int y) {
    var section = chunk.getSection(chunk.getSectionIndex(y));
    if (!section.maybeHas(s -> s.getFluidState().is(FluidTags.WATER))) return false;
    boolean solid = false, water = false;
    for (int i = 0; i < 256; i++) {
      var state = section.getBlockState(i & 15, y & 15, i >> 4);
      if (state.getFluidState().is(FluidTags.WATER)) water = true;
      else if (state.blocksMotion()) solid = true;
      if (solid && water) return true;
    }
    return false;
  }

  public static void carve(
      NoiseBasedChunkGenerator generator,
      WorldGenRegion region,
      RandomState random,
      ChunkAccess chunk) {
    if (!(region instanceof DistantWork.Region)
        || !DistantWork.temporary(chunk)
        || chunk.getClass() != ProtoChunk.class
        || !mixed(chunk, generator.getSeaLevel() - 1)) return;
    var step = GenerationStep.Carving.AIR;
    var scratch = (ProtoChunk) chunk;
    if (scratch.getCarvingMask(step) != null) return;
    // The surface step normally populated this. Never synthesize a missing aquifer.
    var noise = scratch.getOrCreateNoiseChunk(c -> null);
    if (noise == null) return;
    var level = region.getLevel();
    var source = generator.getBiomeSource();
    var biomes =
        level
            .getBiomeManager()
            .withDifferentSource((x, y, z) -> source.getNoiseBiome(x, y, z, random.sampler()));
    var context =
        new CarvingContext(
            generator,
            region.registryAccess(),
            scratch.getHeightAccessorForGeneration(),
            noise,
            random,
            generator.generatorSettings().value().surfaceRule());
    var mask = scratch.getOrCreateCarvingMask(step);
    var center = chunk.getPos();
    long seed = level.getSeed();
    var rng = new WorldgenRandom(new LegacyRandomSource(0L));
    // Vanilla checks a 17 x 17 grid of start positions. Resolve each donor biome
    // directly from its seeded sampler. A DH region cannot load that ring of chunks.
    for (int x = center.x - 8; x <= center.x + 8; x++)
      for (int z = center.z - 8; z <= center.z + 8; z++) {
        var biome = source.getNoiseBiome(x << 2, 0, z << 2, random.sampler());
        var rules = generator.getBiomeGenerationSettings(biome);
        int index = 0;
        for (var entry : rules.getCarvers(step)) {
          // Keep the original salt even when skipping deep-only and external carvers.
          long salt = seed + index++;
          if (!entry.is(Carvers.CAVE) && !entry.is(Carvers.CANYON)) continue;
          var carver = entry.value();
          if (carver.worldCarver() != WorldCarver.CAVE
              && carver.worldCarver() != WorldCarver.CANYON) continue;
          rng.setLargeFeatureSeed(salt, x, z);
          if (carver.isStartChunk(rng)) {
            carver.carve(
                context, scratch, biomes::getBiome, rng, noise.aquifer(), new ChunkPos(x, z), mask);
          }
        }
      }
  }
}
