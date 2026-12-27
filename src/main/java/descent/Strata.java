package descent;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.DensityFunction;

public final class Strata extends BiomeSource {
  // Read the built-in biomes from the world's registry. This leaves the six-layer
  // codec intact, so worlds saved before 0.3 can use the new mix in fresh chunks.
  public static final MapCodec<Strata> CODEC =
      RecordCodecBuilder.mapCodec(
          i ->
              i.group(
                      BiomeSource.CODEC.fieldOf("surface").forGetter((Strata s) -> s.surface),
                      Biome.CODEC.listOf(6, 6).fieldOf("layers").forGetter((Strata s) -> s.layers),
                      RegistryOps.<Biome, Strata>retrieveGetter(Registries.BIOME))
                  .apply(i, Strata::new));
  private final BiomeSource surface;
  private final List<Holder<Biome>> layers;
  private final List<Holder<Biome>> nether;
  private static final List<ResourceKey<Biome>> VANILLA =
      List.of(
          Biomes.NETHER_WASTES,
          Biomes.CRIMSON_FOREST,
          Biomes.WARPED_FOREST,
          Biomes.SOUL_SAND_VALLEY,
          Biomes.BASALT_DELTAS);

  private Strata(BiomeSource surface, List<Holder<Biome>> layers, HolderGetter<Biome> registry) {
    this.surface = surface;
    this.layers = List.copyOf(layers);
    this.nether = VANILLA.stream().<Holder<Biome>>map(registry::getOrThrow).toList();
  }

  public static int band(int y) {
    return y > -320 ? 0 : y > -640 ? 1 : y > -1000 ? 2 : y > -1320 ? 3 : y > -1660 ? 4 : 5;
  }

  protected MapCodec<? extends BiomeSource> codec() {
    return CODEC;
  }

  protected Stream<Holder<Biome>> collectPossibleBiomes() {
    return Stream.concat(
        surface.possibleBiomes().stream(), Stream.concat(layers.stream(), nether.stream()));
  }

  // Both chunk generation and structure searches have the same seeded climate
  // fields. Sample at a fixed position so adjacent regions agree on the map.
  private static final DensityFunction.SinglePointContext ORIGIN =
      new DensityFunction.SinglePointContext(0, 0, 0);

  private static long climateSalt(Climate.Sampler sampler) {
    long a = Math.round(sampler.temperature().compute(ORIGIN) * 1000000);
    long b = Math.round(sampler.humidity().compute(ORIGIN) * 1000000);
    return (a << 32) ^ (b & 0xffffffffL);
  }

  // Coordinates are in four-block cells. Jittered 112 x 88 x 112 block regions
  // give each layer some vertical variety without fragmenting individual caves.
  private static int region(int x, int y, int z, long salt) {
    double u = x / 28.0, v = y / 22.0, w = z / 28.0;
    int ix = (int) Math.floor(u), iy = (int) Math.floor(v), iz = (int) Math.floor(w);
    double best = Double.POSITIVE_INFINITY;
    int winner = 0;
    for (int a = ix; a <= ix + 1; a++)
      for (int b = iy; b <= iy + 1; b++)
        for (int c = iz; c <= iz + 1; c++) {
          long h = Terrain.hash(salt, a, b, c);
          double dx = u - a + ((h & 1023) - 511.5) * 0.00055;
          double dy = v - b + (((h >>> 10) & 1023) - 511.5) * 0.00055;
          double dz = w - c + (((h >>> 20) & 1023) - 511.5) * 0.00055;
          double distance = dx * dx + dy * dy + dz * dz;
          if (distance < best) {
            best = distance;
            winner = (int) (h >>> 61);
          }
        }
    return winner;
  }

  public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
    if (y >= -16) return surface.getNoiseBiome(x, y, z, sampler);
    // Leave two cells for Minecraft's fuzzy boundary at the portal threshold.
    if (y <= -252) {
      int choice = region(x, y, z, climateSalt(sampler));
      if (choice < nether.size()) return nether.get(choice);
    }
    return layers.get(band(y * 4));
  }
}
