package descent;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.*;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.*;

/** Immutable world-local choices. Absence of the field preserves the 3.4 generator. */
public record TerrainOptions(
    int depth,
    int caves,
    int frequency,
    boolean rivers,
    boolean islands,
    int thickness,
    boolean ores,
    boolean biomes,
    Geology geology) {
  public TerrainOptions(int d, int c, int f, boolean r, boolean i, int t, boolean o, boolean b) {
    this(d, c, f, r, i, t, o, b, Geology.DEFAULT);
  }

  public static final TerrainOptions DEFAULT =
      new TerrainOptions(2, 0, 100, true, true, 256, true, true);
  public static final Codec<TerrainOptions> CODEC =
      RecordCodecBuilder.create(
          i ->
              i.group(
                      Codec.intRange(0, 2)
                          .optionalFieldOf("ocean_depth", 2)
                          .forGetter(TerrainOptions::depth),
                      Codec.intRange(0, 2)
                          .optionalFieldOf("cave_size", 0)
                          .forGetter(TerrainOptions::caves),
                      Codec.intRange(50, 150)
                          .optionalFieldOf("cave_frequency", 100)
                          .forGetter(TerrainOptions::frequency),
                      Codec.BOOL.optionalFieldOf("rivers", true).forGetter(TerrainOptions::rivers),
                      Codec.BOOL
                          .optionalFieldOf("volcanic_islands", true)
                          .forGetter(TerrainOptions::islands),
                      Codec.intRange(0, 4)
                          .optionalFieldOf("nether_steps", 0)
                          .forGetter(t -> (t.thickness - 256) / 64),
                      Codec.BOOL
                          .optionalFieldOf("modded_ores", true)
                          .forGetter(TerrainOptions::ores),
                      Codec.BOOL
                          .optionalFieldOf("modded_biomes", true)
                          .forGetter(TerrainOptions::biomes),
                      Geology.CODEC
                          .optionalFieldOf("geology")
                          .forGetter(
                              t -> t.geology.enabled ? Optional.of(t.geology) : Optional.empty()))
                  .apply(
                      i,
                      (d, c, f, r, v, n, o, b, g) ->
                          new TerrainOptions(
                              d, c, f, r, v, 256 + n * 64, o, b, g.orElse(Geology.LEGACY))));

  public TerrainOptions {
    if (depth < 0
        || depth > 2
        || caves < 0
        || caves > 2
        || frequency < 50
        || frequency > 150
        || thickness < 256
        || thickness > 512
        || thickness % 64 != 0)
      throw new IllegalArgumentException("Terrain settings outside supported range");
  }

  public int top() {
    return Depth.BEYOND + thickness - 1;
  }

  public int floor(boolean integrated) {
    return depth == 0 ? 63 : depth == 1 ? -576 : integrated ? top() + 49 : HadalOcean.FLOOR;
  }

  public static final ResourceKey<DensityFunction> MASSIVE =
      ResourceKey.create(
          Registries.DENSITY_FUNCTION, ResourceLocation.parse("descent:massive_seas"));

  /** Change only the Overworld entry. Preserve added dimensions and the selected noise settings. */
  public WorldDimensions apply(
      RegistryAccess access, WorldDimensions dimensions, int size, boolean integrated) {
    if (!(dimensions.overworld() instanceof NoiseBasedChunkGenerator generator)
        || !(generator.getBiomeSource() instanceof Strata base)
        || !base.hadal
        || base.integrated != integrated
        || base.oceanShape.isPresent() != (size > 0))
      throw new IllegalStateException("Expected matching Hadal preset");
    java.util.Optional<net.minecraft.core.Holder<DensityFunction>> shape =
        size == 2
            ? Optional.of(
                access
                    .<DensityFunction>registryOrThrow(Registries.DENSITY_FUNCTION)
                    .getHolderOrThrow(MASSIVE))
            : base.oceanShape;
    var source = base.configured(this, shape, access);
    var type =
        access
            .registryOrThrow(Registries.DIMENSION_TYPE)
            .getHolderOrThrow(Depth.type(integrated, thickness));
    var stems = new LinkedHashMap<>(dimensions.dimensions());
    stems.put(
        LevelStem.OVERWORLD,
        new LevelStem(type, new NoiseBasedChunkGenerator(source, generator.generatorSettings())));
    return new WorldDimensions(stems);
  }
}
