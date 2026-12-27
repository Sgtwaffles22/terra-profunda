package descent;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * Bind real registry holders after NeoForge applies biome modifiers, before the first level loads.
 */
final class BiomeBridge {
  private static final org.slf4j.Logger LOG = LogUtils.getLogger();
  private static final Set<String> TAGS =
      Set.of(
          "minecraft:is_nether",
          "c:is_nether",
          "c:is_nether_forest",
          "forge:is_nether",
          "neoforge:is_nether",
          "descent:nether_biomes");

  private static final class Settings {
    boolean autoDiscover = true;
    int regionPercent = 25;
    List<String> exclude = new ArrayList<>();
    List<Extra> extra = new ArrayList<>();
  }

  private static final class Extra {
    String biome;
    int minY = -2000, maxY = -1000, weight = 1;
    String floor = "minecraft:netherrack";
  }

  private record Rule(Holder<Biome> biome, int low, int high, int weight, Block floor) {}

  // The seed of a region is independent of the biome pool. Adding new biomes only
  // changes regions allocated to this pool. Empty altitude ranges use the original mix.
  static final class Pool {
    private final int percent;

    private record Row(List<Rule> rules, int total) {}

    private static final int BOTTOM = -2000 / 4, TOP = -1008 / 4;
    private final Row[] rows = new Row[TOP - BOTTOM + 1];
    final Set<Holder<Biome>> possible;
    final Map<ResourceKey<Biome>, Block> floors;

    private Pool(int percent, Collection<Rule> rules, Set<Holder<Biome>> possible) {
      this.percent = percent;
      this.possible = Collections.unmodifiableSet(new LinkedHashSet<>(possible));
      var materials = new HashMap<ResourceKey<Biome>, Block>();
      for (var rule : rules) materials.put(rule.biome.unwrapKey().orElseThrow(), rule.floor);
      floors = Map.copyOf(materials);
      for (int i = 0; i < rows.length; i++) {
        int y = (i + BOTTOM) * 4;
        var active = rules.stream().filter(r -> y >= r.low && y <= r.high).toList();
        rows[i] = new Row(active, active.stream().mapToInt(Rule::weight).sum());
      }
    }

    Holder<Biome> choose(int quartY, long region) {
      int i = quartY - BOTTOM;
      if (i < 0 || i >= rows.length || rows[i].total == 0) return null;
      // Use independent bits from the base 3/8 custom, 5/8 vanilla choice.
      if (((region >>> 32) & 0xffff) * 100 >= percent * 65536L) return null;
      long ticket = (region & 0xffffffffL) % rows[i].total;
      for (var r : rows[i].rules) {
        ticket -= r.weight;
        if (ticket < 0) return r.biome;
      }
      throw new IllegalStateException("Bad biome weight total");
    }
  }

  static boolean tagged(Holder<Biome> biome) {
    return biome.tags().anyMatch(tag -> TAGS.contains(tag.location().toString()));
  }

  static void start(ServerAboutToStartEvent event) {
    var access = event.getServer().registryAccess();
    var stem = access.registryOrThrow(Registries.LEVEL_STEM).get(LevelStem.OVERWORLD);
    if (stem == null || !(stem.generator().getBiomeSource() instanceof Strata source)) return;
    Path path = FMLPaths.CONFIGDIR.get().resolve("long-descent-biomes.json");
    source.install(null);
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Settings()), StandardOpenOption.CREATE_NEW);
      var config = gson.fromJson(Files.readString(path), Settings.class);
      if (config.regionPercent < 0 || config.regionPercent > 100)
        throw new IllegalArgumentException("regionPercent must be 0 to 100");
      var registry = access.registryOrThrow(Registries.BIOME);
      var entries = new TreeMap<ResourceLocation, Extra>();
      if (config.autoDiscover) {
        // Some worldgen mods register with the Nether generator but omit biome tags.
        var nether = access.registryOrThrow(Registries.LEVEL_STEM).get(LevelStem.NETHER);
        if (nether != null) {
          for (var h : nether.generator().getBiomeSource().possibleBiomes())
            h.unwrapKey().ifPresent(k -> entries.put(k.location(), new Extra()));
        }
        registry
            .holders()
            .filter(BiomeBridge::tagged)
            .forEach(h -> entries.put(h.key().location(), new Extra()));
      }
      for (var ex : config.extra) {
        var id = ex == null || ex.biome == null ? null : ResourceLocation.tryParse(ex.biome);
        if (id == null) {
          LOG.warn("Invalid Long Descent biome entry");
          continue;
        }
        entries.put(id, ex);
      }
      for (String id : config.exclude) entries.remove(ResourceLocation.parse(id));
      var accepted = new ArrayList<Rule>();
      var possible = new LinkedHashSet<>(source.possibleBiomes());
      if (config.regionPercent == 0) entries.clear();
      for (var entry : entries.entrySet()) {
        var id = entry.getKey();
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("descent")) continue;
        var holder = registry.getHolder(ResourceKey.create(Registries.BIOME, id)).orElse(null);
        var ex = entry.getValue();
        if (holder == null
            || ex.weight < 1
            || ex.weight > 1000
            || ex.minY < -2000
            || ex.maxY > -1000
            || ex.minY > ex.maxY
            || Math.ceilDiv(ex.minY, 4) > Math.min(Pool.TOP, Math.floorDiv(ex.maxY, 4))) {
          LOG.warn("Skipping unavailable biome or invalid depth/weight for {}", id);
          continue;
        }
        var blockId = ex.floor == null ? null : ResourceLocation.tryParse(ex.floor);
        Block floor =
            blockId == null ? null : BuiltInRegistries.BLOCK.getOptional(blockId).orElse(null);
        if (floor == null
            || !floor.defaultBlockState().isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
            || floor.defaultBlockState().hasBlockEntity()
            || !floor.defaultBlockState().getFluidState().isEmpty()
            || floor instanceof FallingBlock) {
          LOG.warn("Skipping {} with unsupported floor {}", id, ex.floor);
          continue;
        }
        if (!compatible(stem.generator(), possible, holder)) continue;
        possible.add(holder);
        accepted.add(new Rule(holder, ex.minY, ex.maxY, ex.weight, floor));
      }
      if (!accepted.isEmpty()) source.install(new Pool(config.regionPercent, accepted, possible));
      LOG.info(
          "Long Descent Nether biome pool ({}%): {}",
          config.regionPercent,
          accepted.stream()
              .map(r -> r.biome.unwrapKey().orElseThrow().location().toString())
              .toList());
    } catch (Exception e) {
      LOG.error("Cannot load {}. Using the original eight Nether biomes.", path, e);
    }
    stem.generator().refreshFeaturesPerStep();
    StructureBridge.load(access, source);
    MobBridge.load(access, source);
    FeatureBridge.load(access, source);
  }

  private static boolean compatible(
      ChunkGenerator generator, Set<Holder<Biome>> possible, Holder<Biome> candidate) {
    var trial = new ArrayList<>(possible);
    trial.add(candidate);
    try {
      FeatureSorter.buildFeaturesPerStep(
          trial, h -> generator.getBiomeGenerationSettings(h).features(), false);
      return true;
    } catch (IllegalStateException e) {
      LOG.warn(
          "Skipping {} due to incompatible feature order: {}",
          candidate.unwrapKey().orElseThrow().location(),
          e.getMessage());
      return false;
    }
  }

  private BiomeBridge() {}
}
