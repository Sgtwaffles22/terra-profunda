package descent;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.*;

public final class Strata extends BiomeSource {
  public static final MapCodec<Strata> CODEC =
      RecordCodecBuilder.mapCodec(
          i ->
              i.group(
                      BiomeSource.CODEC.fieldOf("surface").forGetter((Strata s) -> s.surface),
                      Biome.CODEC.listOf(6, 6).fieldOf("layers").forGetter((Strata s) -> s.layers))
                  .apply(i, Strata::new));
  private final BiomeSource surface;
  private final List<Holder<Biome>> layers;

  private Strata(BiomeSource surface, List<Holder<Biome>> layers) {
    this.surface = surface;
    this.layers = List.copyOf(layers);
  }

  public static int band(int y) {
    return y > -320 ? 0 : y > -640 ? 1 : y > -1000 ? 2 : y > -1320 ? 3 : y > -1660 ? 4 : 5;
  }

  protected MapCodec<? extends BiomeSource> codec() {
    return CODEC;
  }

  protected Stream<Holder<Biome>> collectPossibleBiomes() {
    return Stream.concat(surface.possibleBiomes().stream(), layers.stream());
  }

  public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
    return y >= -16 ? surface.getNoiseBiome(x, y, z, sampler) : layers.get(band(y * 4));
  }
}
