package descent;

import static net.minecraft.world.level.levelgen.placement.PlacementModifierType.*;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.*;
import net.neoforged.fml.loading.FMLPaths;

/** Resolve registered features once, after NeoForge's biome modifiers have run. */
public final class FeatureBridge {
  private static final org.slf4j.Logger LOG = LogUtils.getLogger();
  private static final Set<String> TAGS =
      Set.of(
          "descent:nether_features",
          "c:nether_features",
          "c:is_nether",
          "minecraft:is_nether",
          "neoforge:is_nether",
          "forge:is_nether");

  private static final class Settings {
    boolean autoDiscover = true;
    int maxAttemptsPerFeature = 64;
    List<String> exclude = new ArrayList<>();
    List<Extra> extra = new ArrayList<>();
  }

  private static final class Extra {
    String feature;
    List<String> biomes = new ArrayList<>();
    String placement = "auto";
    int minY = -2026, maxY = -1001, attempts = -1;
  }

  enum Mode {
    AUTO,
    FLOOR,
    CEILING,
    LAVA,
    RANDOM,
    BURIED
  }

  record Rule(
      ResourceLocation id,
      PlacedFeature placed,
      Set<Holder<Biome>> targets,
      int step,
      Mode mode,
      int low,
      int high,
      int attempts,
      int cap,
      Sampling sampling) {}

  // Placement modifiers and feature IDs stay constant across all chunks in this world.
  record Sampling(boolean height, boolean square, int passes, int salt) {
    static Sampling of(PlacedFeature placed, int attempts, ResourceLocation id) {
      boolean height = false, square = false, layers = false;
      for (var modifier : placed.placement()) {
        var type = modifier.type();
        height |= type == HEIGHTMAP || type == HEIGHT_RANGE || type == COUNT_ON_EVERY_LAYER;
        square |= type == IN_SQUARE;
        layers |= type == COUNT_ON_EVERY_LAYER;
      }
      return new Sampling(
          height, square, attempts >= 0 ? attempts : layers ? 16 : 1, id.toString().hashCode());
    }
  }

  record Plan(Set<PlacedFeature> managed, List<Rule> rules) {
    static final Plan EMPTY = new Plan(Set.of(), List.of());
  }

  public interface Region {
    void descent$limit(int low, int high);
  }

  private static String name(Holder<Biome> h) {
    return h.unwrapKey().orElseThrow().location().toString();
  }

  // Several mods use custom ore generators with their own configuration classes.
  private static boolean ore(ConfiguredFeature<?, ?> config) {
    if (config.config() instanceof OreConfiguration) return true;
    var id = BuiltInRegistries.FEATURE.getKey(config.feature());
    return id != null
        && Arrays.stream(id.getPath().split("[_/]"))
            .anyMatch(t -> t.equals("ore") || t.equals("ores"));
  }

  static void load(RegistryAccess access, Strata source) {
    var path = FMLPaths.CONFIGDIR.get().resolve("long-descent-features.json");
    source.features = Plan.EMPTY;
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Settings()), StandardOpenOption.CREATE_NEW);
      var settings = gson.fromJson(Files.readString(path), Settings.class);
      if (settings.maxAttemptsPerFeature < 1 || settings.maxAttemptsPerFeature > 256)
        throw new IllegalArgumentException("maxAttemptsPerFeature must be 1 to 256");
      var registry = access.registryOrThrow(Registries.PLACED_FEATURE);
      var biomes = access.registryOrThrow(Registries.BIOME);
      var deep = biomes.holders().filter(source::undergroundNether).toList();
      // Use identity here. Two different entries may have identical placement settings.
      var caveBiomes = biomes.holders().filter(source::cave).toList();
      var caveFeatures = Collections.newSetFromMap(new IdentityHashMap<PlacedFeature, Boolean>());
      var netherFeatures = Collections.newSetFromMap(new IdentityHashMap<PlacedFeature, Boolean>());
      var owners = new IdentityHashMap<PlacedFeature, Set<String>>();
      var shared = Collections.newSetFromMap(new IdentityHashMap<PlacedFeature, Boolean>());
      var steps = new IdentityHashMap<PlacedFeature, Integer>();
      for (var h : biomes.holders().toList()) {
        boolean cave = source.cave(h);
        boolean active = source.undergroundNether(h) || cave;
        var features = h.value().getGenerationSettings().features();
        for (int step = 0; step < features.size(); step++)
          for (var ref : features.get(step)) {
            var pf = ref.value();
            if (cave && source.nativeSurface(h)) shared.add(pf);
            if (active) {
              (cave ? caveFeatures : netherFeatures).add(pf);
              owners.computeIfAbsent(pf, k -> new HashSet<>()).add(name(h));
              steps.merge(pf, step, Math::min);
            } else if (source.possibleBiomes().contains(h)) shared.add(pf);
          }
      }
      var selected = new TreeMap<ResourceLocation, Extra>();
      if (settings.autoDiscover)
        for (var h : registry.holders().toList()) {
          var id = h.key().location();
          if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("descent"))
            continue;
          if (caveFeatures.contains(h.value())
              || h.tags().anyMatch(t -> t.location().toString().equals("descent:cave_features"))) {
            if (netherFeatures.contains(h.value())) {
              shared.add(h.value());
              continue;
            }
            var ex = new Extra();
            ex.minY = -990;
            ex.maxY = -76;
            selected.put(id, ex);
          } else if (owners.containsKey(h.value())
              || h.tags().anyMatch(t -> TAGS.contains(t.location().toString())))
            selected.put(id, new Extra());
        }
      for (var ex : settings.extra) {
        var id = ex == null || ex.feature == null ? null : ResourceLocation.tryParse(ex.feature);
        if (id != null) selected.put(id, ex);
        else LOG.warn("Ignoring invalid Nether feature ID");
      }
      for (var id : settings.exclude) selected.remove(ResourceLocation.parse(id));
      var managed = Collections.newSetFromMap(new IdentityHashMap<PlacedFeature, Boolean>());
      var rules = new ArrayList<Rule>();
      for (var item : selected.entrySet()) {
        var id = item.getKey();
        var pf = registry.get(id);
        var ex = item.getValue();
        if (pf == null
            || shared.contains(pf)
            || id.getNamespace().equals("minecraft")
            || pf.getFeatures().anyMatch(FeatureBridge::ore)
            || pf.placement().stream()
                .anyMatch(p -> p.type() == CARVING_MASK_PLACEMENT || p.type() == FIXED_PLACEMENT)) {
          if (ex.feature != null)
            LOG.warn("Skipping unavailable, shared or unsupported feature {}", id);
          continue;
        }
        Mode mode;
        try {
          mode = Mode.valueOf(Objects.toString(ex.placement, "").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException bad) {
          LOG.warn("Invalid placement for {}", id);
          continue;
        }
        boolean cave = ex.minY >= -999;
        if (!source.integrated && !cave) continue;
        if (ex.minY < -2026
            || ex.maxY > (cave ? -68 : -1001)
            || ex.minY > ex.maxY
            || ex.attempts < -1
            || ex.attempts > 256
            || ex.biomes == null) {
          LOG.warn("Invalid Nether feature settings for {}", id);
          continue;
        }
        var nativeIds = owners.getOrDefault(pf, Set.of());
        var targets = new HashSet<Holder<Biome>>();
        for (var h : cave ? caveBiomes : deep) {
          boolean allowed =
              ex.biomes.isEmpty()
                  ? nativeIds.isEmpty()
                      || nativeIds.contains(name(h))
                      || Strata.DONORS.getOrDefault(name(h), List.of()).stream()
                          .anyMatch(nativeIds::contains)
                  : ex.biomes.contains(name(h))
                      || h.tags().anyMatch(t -> ex.biomes.contains("#" + t.location()));
          if (allowed) targets.add(h);
        }
        if (targets.isEmpty()) {
          LOG.warn("No active Nether biome for {}", id);
          continue;
        }
        if (managed.add(pf))
          rules.add(
              new Rule(
                  id,
                  pf,
                  Set.copyOf(targets),
                  steps.getOrDefault(pf, 9),
                  mode,
                  source.height(ex.minY),
                  cave
                      ? source.height(ex.maxY)
                      : Math.min(source.top() - 1, source.height(ex.maxY)),
                  ex.attempts,
                  settings.maxAttemptsPerFeature,
                  Sampling.of(pf, ex.attempts, id)));
      }
      rules.sort(Comparator.comparingInt(Rule::step).thenComparing(Rule::id));
      source.features = new Plan(Collections.unmodifiableSet(managed), List.copyOf(rules));
      LOG.info("Terra Profunda underground features: {}", rules.stream().map(Rule::id).toList());
    } catch (Exception e) {
      LOG.error("Cannot read {}. Leaving native feature placement intact.", path, e);
    }
  }

  public static boolean managed(ChunkGenerator gen, PlacedFeature pf) {
    return gen.getBiomeSource() instanceof Strata s && s.features.managed.contains(pf);
  }

  public static void decorate(WorldGenRegion level, ChunkGenerator generator, ChunkAccess chunk) {
    if (level instanceof DistantWork.Region && DistantWork.temporary(chunk)) return;
    if (!(generator.getBiomeSource() instanceof Strata source)
        || !descent.Depth.supported(chunk.getMinBuildHeight())
        || source.features.rules.isEmpty()) return;
    var region = (Region) (Object) level;
    try {
      for (var rule : source.features.rules) {
        if (rule.attempts == 0) continue;
        int low = Math.max(chunk.getMinBuildHeight() + 6, rule.low);
        if (low > rule.high) continue;
        region.descent$limit(low, rule.high);
        level.setCurrentlyGenerating(() -> rule.id.toString());
        FeaturePlacement.place(level, generator, chunk, rule);
      }
    } finally {
      region.descent$limit(Integer.MIN_VALUE, Integer.MAX_VALUE);
      level.setCurrentlyGenerating(null);
    }
  }

  private FeatureBridge() {}
}
