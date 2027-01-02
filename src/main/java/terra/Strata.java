package terra;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class Strata extends BiomeSource {
  // Read the built-in biomes from the world's registry. This leaves the six-layer
  // codec intact, so worlds saved before 0.3 can use the new mix in fresh chunks.
  public static final MapCodec<Strata> CODEC =
      RecordCodecBuilder.mapCodec(
          i ->
              i.group(
                      BiomeSource.CODEC.fieldOf("surface").forGetter((Strata s) -> s.surface),
                      Biome.CODEC.listOf(6, 6).fieldOf("layers").forGetter((Strata s) -> s.layers),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("hadal", false)
                          .forGetter(s -> s.hadal),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("integrated_nether", true)
                          .forGetter(s -> s.integrated),
                      DensityFunction.CODEC
                          .optionalFieldOf("large_oceans")
                          .forGetter(s -> s.oceanShape),
                      TerrainOptions.CODEC
                          .optionalFieldOf("terrain")
                          .forGetter(s -> s.modern ? Optional.of(s.options) : Optional.empty()),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("continuous_regions", false)
                          .forGetter(s -> s.continuous),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("natural_caves", false)
                          .forGetter(s -> s.naturalCaves),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("flat_oceans", false)
                          .forGetter(s -> s.flatOceans),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("refined_terrain", false)
                          .forGetter(s -> s.refined),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("terrain_polish", false)
                          .forGetter(s -> s.polished),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("smooth_shelves", false)
                          .forGetter(s -> s.smoothShelves),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("blended_terrain", false)
                          .forGetter(s -> s.blended),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("ascension", false)
                          .forGetter(s -> s.ascension),
                      com.mojang.serialization.Codec.BOOL
                          .optionalFieldOf("compact_peaks", false)
                          .forGetter(s -> s.mountains.compact),
                      RegistryOps.<Biome, Strata>retrieveGetter(Registries.BIOME))
                  .apply(i, Strata::new));
  static final Map<String, List<String>> DONORS =
      Map.of(
          "terra:crimson_rift", List.of("minecraft:crimson_forest", "minecraft:warped_forest"),
          "terra:soul_catacombs", List.of("minecraft:soul_sand_valley"),
          "terra:cinder_sea", List.of("minecraft:basalt_deltas", "minecraft:nether_wastes"));
  public final boolean ascension;
  public final Ascension mountains;
  public static final ResourceKey<Biome> HIGH_PEAKS = ResourceKey.create(
      Registries.BIOME, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("terra", "high_peaks"));
  private final Holder<Biome> summit;
  private final List<Holder<Biome>> alpine;
  public final boolean hadal, integrated, modern;
  public final TerrainOptions options;
  public final Geology geo;
  public final boolean continuous,
      naturalCaves,
      flatOceans,
      refined,
      polished,
      smoothShelves,
      blended;

  Strata configured(
      TerrainOptions draft,
      Optional<Holder<DensityFunction>> shape,
      net.minecraft.core.RegistryAccess access) {
    return new Strata(
        surface,
        layers,
        true,
        integrated,
        shape,
        Optional.of(draft),
        continuous,
        naturalCaves,
        flatOceans,
        refined,
        polished,
        smoothShelves,
        blended,
        ascension,
        mountains.compact,
        access.registryOrThrow(Registries.BIOME).asLookup());
  }

  public int seaFloor() {
    return options.floor(integrated);
  }

  public int caveQuart() {
    return hadal ? (top() >> 2) + 3 : -248;
  }

  public int netherQuart() {
    return hadal ? (top() >> 2) - 2 : -252;
  }

  public int size() {
    return oceanShape.map(h -> h.is(TerrainOptions.MASSIVE) ? 2 : 1).orElse(0);
  }

  public final Optional<Holder<DensityFunction>> oceanShape;

  // Replace the shared continentalness field in both the climate sampler and
  // terrain splines. mapAll resolves registry holders to direct holders, so
  // normalize the comparison tree the same way. No global registry edits.
  public NoiseGeneratorSettings oceanSettings(NoiseGeneratorSettings settings) {
    if (!hadal || oceanShape.isEmpty()) return settings;
    var original = settings.noiseRouter();
    var continents = original.continents();
    if (continents instanceof DensityFunctions.HolderHolder h) continents = h.function().value();
    var match = continents.mapAll(f -> f);
    var field = oceanShape.get().value();
    var router = original.mapAll(f -> f.equals(match) ? field : f);
    return new NoiseGeneratorSettings(
        settings.noiseSettings(),
        settings.defaultBlock(),
        settings.defaultFluid(),
        router,
        settings.surfaceRule(),
        settings.spawnTarget(),
        settings.seaLevel(),
        settings.disableMobGeneration(),
        settings.aquifersEnabled(),
        settings.oreVeinsEnabled(),
        settings.useLegacyRandomSource());
  }

  public int top() {
    return hadal ? (integrated ? options.top() : Depth.HADAL_TOP) : -1000;
  }

  // Existing integration files are authored in classic Y coordinates. Keep the
  // surface, lava sea and reef fixed and scale the two intervening ranges.
  public int height(int y) {
    if (!hadal || y >= -64 || y <= -1952) return y;
    if (y > -1000) return -64 + (int) Math.round((y + 64) * (-65.0 - top()) / 935);
    return top() + (int) Math.round((y + 1000) * (1952.0 + top()) / 952);
  }

  public int bandAt(int y) {
    if (!hadal) return band(y);
    return y > -533 ? 0 : y > -1119 ? 1 : y > top() ? 2 : y > -1836 ? 3 : y > -1898 ? 4 : 5;
  }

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

  private Strata(
      BiomeSource surface,
      List<Holder<Biome>> layers,
      boolean hadal,
      boolean integrated,
      Optional<Holder<DensityFunction>> oceanShape,
      Optional<TerrainOptions> options,
      boolean continuous,
      boolean naturalCaves,
      boolean flatOceans,
      boolean refined,
      boolean polished,
      boolean smoothShelves,
      boolean blended,
      boolean ascension,
      boolean compactPeaks,
      HolderGetter<Biome> registry) {
    this.ascension = ascension && hadal;
    mountains =
        this.ascension && compactPeaks
            ? options
                .flatMap(TerrainOptions::mountains)
                .map(
                    m ->
                        new Ascension(
                            m, options.orElseThrow().generation(), options.orElseThrow().geology()))
                .orElse(Ascension.COMPACT)
            : Ascension.LEGACY;
    summit = this.ascension && mountains.generation >= 15 ? registry.getOrThrow(HIGH_PEAKS) : null;
    this.alpine =
        this.ascension
            ? List.of(
                    Biomes.TAIGA,
                    Biomes.MEADOW,
                    Biomes.GROVE,
                    Biomes.SNOWY_SLOPES,
                    Biomes.JAGGED_PEAKS,
                    Biomes.FROZEN_PEAKS)
                .stream()
                .<Holder<Biome>>map(registry::getOrThrow)
                .toList()
            : List.of();
    this.continuous = continuous;
    this.naturalCaves = naturalCaves && continuous;
    this.modern = hadal && options.isPresent();
    this.flatOceans = modern && flatOceans;
    this.refined = this.flatOceans && this.naturalCaves && refined;
    this.polished = this.refined && polished;
    this.smoothShelves = this.refined && smoothShelves;
    this.blended = this.smoothShelves && blended;
    this.options = modern ? options.get() : TerrainOptions.DEFAULT;
    this.geo = modern ? this.options.geology() : Geology.LEGACY;
    this.surface = surface;
    this.oceanShape = oceanShape;
    this.hadal = hadal;
    this.integrated = integrated;
    this.layers = List.copyOf(layers);
    this.nether = VANILLA.stream().<Holder<Biome>>map(registry::getOrThrow).toList();
  }

  // Each generator owns its own bounded, lazily populated border samples.
  final java.util.concurrent.atomic.AtomicReferenceArray<Terrain.Edge> borders =
      new java.util.concurrent.atomic.AtomicReferenceArray<>(512);
  // Only populated by the optional DH scratch biome pass. Never shared between worlds.
  final ScratchBiomes.Cache scratchBiomes = new ScratchBiomes.Cache();
  volatile DeepOres.Plan orePlan;
  private volatile NetherTerrain netherTerrain;

  void bindNether(net.minecraft.core.RegistryAccess access, long seed) {
    netherTerrain = new NetherTerrain(access, seed, top(), nether);
  }

  NetherTerrain netherTerrain() {
    return netherTerrain;
  }

  private volatile BiomeBridge.Pool pool;
  volatile BiomeBridge.Pool caves;
  volatile MobBridge.Pool mobs = MobBridge.Pool.EMPTY;
  volatile FeatureBridge.Plan features = FeatureBridge.Plan.EMPTY;
  private volatile Map<Structure, StructureBridge.Rule> structures = Map.of();

  void installStructures(Map<Structure, StructureBridge.Rule> rules) {
    structures = Map.copyOf(rules);
  }

  public StructureBridge.Rule rule(Structure structure) {
    return structures.get(structure);
  }

  boolean cave(Holder<Biome> h) {
    var current = caves;
    return layers.subList(0, 3).contains(h)
        || (current != null && current.floors.containsKey(h.unwrapKey().orElseThrow()));
  }

  boolean uniqueSummit(Holder<Biome> h) {
    return h == summit && !surface.possibleBiomes().contains(h) && !layers.contains(h)
        && !nether.contains(h) && !cave(h);
  }

  boolean nativeSurface(Holder<Biome> h) {
    return h == summit || surface.possibleBiomes().contains(h);
  }

  boolean undergroundNether(Holder<Biome> h) {
    if (!integrated) return false;
    if (continuous) return nether.contains(h);
    return nether.contains(h)
        || layers.subList(3, 6).contains(h)
        || floor(h.unwrapKey().orElseThrow()) != null;
  }

  void install(BiomeBridge.Pool pool) {
    caves = null;
    this.pool = pool;
  }

  // Minecraft may have memoized the base set before the server bound its tags.
  @Override
  public Set<Holder<Biome>> possibleBiomes() {
    var active = caves;
    if (active == null) active = pool;
    return active == null ? super.possibleBiomes() : active.possible;
  }

  Block floor(ResourceKey<Biome> biome) {
    var active = pool;
    return active == null ? null : active.floors.get(biome);
  }

  public static int band(int y) {
    return y > -320 ? 0 : y > -640 ? 1 : y > -1000 ? 2 : y > -1320 ? 3 : y > -1660 ? 4 : 5;
  }

  protected MapCodec<? extends BiomeSource> codec() {
    return CODEC;
  }

  protected Stream<Holder<Biome>> collectPossibleBiomes() {
    Stream<Holder<Biome>> sky = surface.possibleBiomes().stream();
    if (summit != null) sky = Stream.concat(sky, Stream.of(summit));
    if (!integrated) return Stream.concat(sky, layers.stream().limit(3));
    return Stream.concat(
        sky,
        Stream.concat(continuous ? layers.stream().limit(3) : layers.stream(), nether.stream()));
  }

  // Both chunk generation and structure searches have the same seeded climate
  // fields. Sample at a fixed position so adjacent regions agree on the map.
  private static final DensityFunction.SinglePointContext ORIGIN =
      new DensityFunction.SinglePointContext(0, 0, 0);

  // A sampler belongs to a seed, and the generation sampler may also own a
  // whole NoiseChunk. Never retain those chunks between tasks on worker threads.
  private record Salt(WeakReference<Climate.Sampler> sampler, long value) {}

  private static final ThreadLocal<Salt> LAST = new ThreadLocal<>();

  static long climateSalt(Climate.Sampler sampler) {
    Salt cached = LAST.get();
    if (cached != null && cached.sampler.refersTo(sampler)) return cached.value;
    long a = Math.round(sampler.temperature().compute(ORIGIN) * 1000000);
    long b = Math.round(sampler.humidity().compute(ORIGIN) * 1000000);
    long salt = (a << 32) ^ (b & 0xffffffffL);
    LAST.set(new Salt(new WeakReference<>(sampler), salt));
    return salt;
  }

  // Coordinates are in four-block cells. Jittered 112 x 88 x 112 block regions
  // give each layer some vertical variety without fragmenting individual caves.
  private static long region(int x, int y, int z, long salt) {
    double u = x / 28.0, v = y / 22.0, w = z / 28.0;
    int ix = (int) Math.floor(u), iy = (int) Math.floor(v), iz = (int) Math.floor(w);
    double best = Double.POSITIVE_INFINITY;
    long winner = 0;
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
            winner = h;
          }
        }
    return winner;
  }

  // Above the highest alpine biome envelope there is only sky. Carry the
  // first empty band's biome upward in new worlds. Cache by quart, never by block.
  private static final class Sky {
    final WeakReference<Climate.Sampler> owner;
    final long[] keys = new long[256];
    final Object[] biomes = new Object[256];

    Sky(Climate.Sampler sampler) {
      owner = new WeakReference<>(sampler);
    }
  }

  private final ThreadLocal<Sky> emptySky = new ThreadLocal<>();

  @SuppressWarnings("unchecked")
  private Holder<Biome> skyBiome(int x, int z, int start, Climate.Sampler sampler) {
    Sky sky = emptySky.get();
    if (sky == null || !sky.owner.refersTo(sampler)) emptySky.set(sky = new Sky(sampler));
    int index = (x & 15) | ((z & 15) << 4);
    long key = ((long) x << 32) | (z & 0xffffffffL);
    if (sky.biomes[index] == null || sky.keys[index] != key) {
      sky.biomes[index] = surface.getNoiseBiome(x, start, z, sampler);
      sky.keys[index] = key;
    }
    return (Holder<Biome>) sky.biomes[index];
  }

  public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
    if (y >= 92 && mountains.alpine && surface instanceof MultiNoiseBiomeSource) {
      int start = (Math.max(319, mountains.peak) + 48) / 4 + 1;
      if (y >= start) return skyBiome(x, z, start, sampler);
    }
    if (ascension && y >= (mountains.compact ? 37 : 56) && y * 4 <= mountains.peak + 48) {
      int band = mountains.biome(sampler, x * 4, y * 4, z * 4);
      if (band == Ascension.SUMMIT) return summit;
      if (band >= 0) return alpine.get(band);
    }
    if (y >= -16) return surface.getNoiseBiome(x, y, z, sampler);
    if (continuous) {
      if (integrated && y * 4 <= top()) {
        var terrain = netherTerrain;
        // The server binds the seed before generation. Menus have no seeded router yet.
        return terrain == null ? nether.get(0) : terrain.biome(x, y, z);
      }
      return underground(x, y, z, climateSalt(sampler));
    }
    // Leave two cells for Minecraft's fuzzy boundary at the portal threshold.
    if (integrated && y <= netherQuart()) {
      long hash = region(x, y, z, climateSalt(sampler));
      var active = pool;
      if (active != null) {
        var imported = active.choose(y, hash);
        if (imported != null) return imported;
      }
      int choice = (int) (hash >>> 61);
      if (choice < nether.size()) return nether.get(choice);
    }
    var mix = caves;
    if (mix != null && y >= caveQuart() && y <= -18) {
      long hash = region(x, y, z, climateSalt(sampler) ^ 0x65b94923L);
      var pick = mix.choose(y, hash);
      if (pick != null) return pick;
    }
    return layers.get(terrainBand(y * 4));
  }

  int layer(Holder<Biome> biome) {
    return layers.indexOf(biome);
  }

  private Holder<Biome> underground(int x, int y, int z, long salt) {
    var regions = BiomeRegions.at(salt);
    long ticket = regions.sample(x, y, z, regions.shift(x, z));
    var mix = caves;
    var pick = mix == null ? null : mix.choose(y, ticket);
    int choice = (int) ((ticket >>> 48) % 3);
    // A temperate selection cannot be rejected by the heat guard. Avoid
    // sampling a second field in the interior of common cave biomes.
    float temperature = pick == null ? 0 : pick.value().getBaseTemperature();
    if (pick != null && temperature >= .15f && temperature < 1.5f) return pick;
    if (pick == null && choice != 2) return layers.get(choice);
    double heat = 0;
    if (y < -18 && (!integrated || y * 4 - top() >= 12)) {
      heat = regions.heat(x, y, z);
      if (refined && integrated) heat *= Relief.smooth((y * 4 - top() - 12) / 84.);
    }
    if (pick != null && BiomeRegions.accepts(temperature, heat)) return pick;
    if (choice == 2 && heat > -.20) choice = (int) (ticket >>> 63);
    return layers.get(choice);
  }

  // Separate-Nether worlds use cave rock and biomes throughout the lower bands.
  int terrainBand(int y) {
    return integrated ? bandAt(y) : Math.min(2, bandAt(y));
  }
}
