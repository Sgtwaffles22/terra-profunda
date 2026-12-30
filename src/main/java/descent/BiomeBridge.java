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
    int minY = Depth.BEYOND, maxY = -1000, weight = 1;
    String floor = "minecraft:netherrack";
  }

  private record Rule(Holder<Biome> biome, int low, int high, int weight, Block floor) {}

  // The seed of a region is independent of the biome pool. Adding new biomes only
  // changes regions allocated to this pool. Empty altitude ranges use the original mix.
  static final class Pool {
    private final int percent;

    private record Row(List<Rule> rules, int total) {}

    private final int bottom;
    private final Row[] rows;
    final Set<Holder<Biome>> possible;
    final Map<ResourceKey<Biome>, Block> floors;

    private Pool(
        int percent,
        Collection<Rule> rules,
        Set<Holder<Biome>> possible,
        boolean caves,
        Strata source) {
      // New cave maps have one weighted table spanning the full Overworld.
      // Keep the old JSON altitude fields only for worlds with legacy placement.
      boolean unrestricted = caves && source.continuous;
      bottom = unrestricted ? Depth.BEYOND >> 2 : caves ? source.caveQuart() : Depth.BEYOND >> 2;
      rows = new Row[unrestricted ? 1 : (caves ? -18 : source.netherQuart()) - bottom + 1];
      this.percent = percent;
      this.possible = Collections.unmodifiableSet(new LinkedHashSet<>(possible));
      var materials = new HashMap<ResourceKey<Biome>, Block>();
      for (var rule : rules) materials.put(rule.biome.unwrapKey().orElseThrow(), rule.floor);
      floors = Map.copyOf(materials);
      for (int i = 0; i < rows.length; i++) {
        int y = (i + bottom) * 4;
        var active =
            unrestricted
                ? List.copyOf(rules)
                : rules.stream().filter(r -> y >= r.low && y <= r.high).toList();
        rows[i] = new Row(active, active.stream().mapToInt(Rule::weight).sum());
      }
    }

    Holder<Biome> choose(int quartY, long region) {
      int i = rows.length == 1 ? 0 : quartY - bottom;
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
    source.install(null);
    if (source.continuous && source.integrated) {
      source.bindNether(access, event.getServer().getWorldData().worldGenOptions().seed());
      LOG.info("Terra Profunda uses the five vanilla Nether biomes");
    } else if (!source.continuous) legacyNether(access, stem, source);
    caves(access, stem.generator(), source);
    stem.generator().refreshFeaturesPerStep();
    StructureBridge.load(access, source);
    if (source.integrated) MobBridge.load(access, source);
    FeatureBridge.load(access, source);
  }

  private static void legacyNether(RegistryAccess access, LevelStem stem, Strata source) {
    Path path = FMLPaths.CONFIGDIR.get().resolve("long-descent-biomes.json");
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Settings()), StandardOpenOption.CREATE_NEW);
      var config = gson.fromJson(Files.readString(path), Settings.class);
      if (config.regionPercent < 0 || config.regionPercent > 100)
        throw new IllegalArgumentException("regionPercent must be 0 to 100");
      var registry = access.registryOrThrow(Registries.BIOME);
      var entries = new TreeMap<ResourceLocation, Extra>();
      if (source.options.biomes() && config.autoDiscover) {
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
          LOG.warn("Invalid Terra Profunda biome entry");
          continue;
        }
        entries.put(id, ex);
      }
      for (String id : config.exclude) entries.remove(ResourceLocation.parse(id));
      var accepted = new ArrayList<Rule>();
      var possible = new LinkedHashSet<>(source.possibleBiomes());
      if (!source.integrated || !source.options.biomes() || config.regionPercent == 0)
        entries.clear();
      for (var entry : entries.entrySet()) {
        var id = entry.getKey();
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("descent")) continue;
        var holder = registry.getHolder(ResourceKey.create(Registries.BIOME, id)).orElse(null);
        var ex = entry.getValue();
        if (holder == null
            || ex.weight < 1
            || ex.weight > 1000
            || ex.minY < Depth.BEYOND
            || ex.maxY > -1000
            || ex.minY > ex.maxY
            || Math.ceilDiv(ex.minY, 4) > Math.min(-252, Math.floorDiv(ex.maxY, 4))) {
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
        accepted.add(
            new Rule(holder, source.height(ex.minY), source.height(ex.maxY), ex.weight, floor));
      }
      if (!accepted.isEmpty())
        source.install(new Pool(config.regionPercent, accepted, possible, false, source));
      LOG.info(
          "Terra Profunda Nether biome pool ({}%): {}",
          config.regionPercent,
          accepted.stream()
              .map(r -> r.biome.unwrapKey().orElseThrow().location().toString())
              .toList());
    } catch (Exception e) {
      LOG.error("Cannot load {}. Using the original eight Nether biomes.", path, e);
    }
  }

  private static Extra cave(String name, int low, int high) {
    var row = new Extra();
    row.biome = "descent:" + name;
    row.minY = low;
    row.maxY = high;
    row.floor = "minecraft:deepslate";
    return row;
  }

  private static final class Caves {
    boolean autoDiscover = true;
    int regionPercent = 58;
    List<String> exclude = new ArrayList<>();
    List<Extra> entries =
        List.of(
            cave("fungal_depths", -400, -100),
            cave("crystal_caverns", -600, -250),
            cave("subterranean_lakes", -700, -300),
            cave("forgotten_forest", -800, -450),
            cave("frozen_abyss", -900, -600),
            cave("magma_fissures", -999, -800));
  }

  private static void caves(RegistryAccess access, ChunkGenerator gen, Strata source) {
    var path = FMLPaths.CONFIGDIR.get().resolve("long-descent-caves.json");
    source.caves = null;
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Caves()), StandardOpenOption.CREATE_NEW);
      var config = gson.fromJson(Files.readString(path), Caves.class);
      if (config.regionPercent < 0 || config.regionPercent > 100)
        throw new IllegalArgumentException("regionPercent must be 0 to 100");
      if (config.regionPercent == 0) return;
      var registry = access.registryOrThrow(Registries.BIOME);
      var entries = new TreeMap<String, Extra>();
      var tags = Set.of("c:is_cave", "c:is_underground", "forge:is_cave", "descent:caves");
      if (source.options.biomes() && config.autoDiscover)
        registry
            .holders()
            .filter(
                h ->
                    !Set.of("minecraft", "descent").contains(h.key().location().getNamespace())
                        && h.tags().anyMatch(t -> tags.contains(t.location().toString())))
            .forEach(h -> entries.put(h.key().location().toString(), cave("", -999, -72)));
      for (var ex : config.entries) if (ex != null && ex.biome != null) entries.put(ex.biome, ex);
      config.exclude.forEach(entries::remove);
      var possible = new LinkedHashSet<>(source.possibleBiomes());
      var accepted = new ArrayList<Rule>();
      for (var entry : entries.entrySet()) {
        var ex = entry.getValue();
        var id = ResourceLocation.tryParse(entry.getKey());
        if (!source.options.biomes()
            && id != null
            && !Set.of("descent", "minecraft").contains(id.getNamespace())) continue;
        var block = ex.floor == null ? null : ResourceLocation.tryParse(ex.floor);
        var floor = block == null ? null : BuiltInRegistries.BLOCK.getOptional(block).orElse(null);
        var holder =
            id == null
                ? null
                : registry.getHolder(ResourceKey.create(Registries.BIOME, id)).orElse(null);
        if (holder == null
            || source.undergroundNether(holder)
            || tagged(holder)
            || ex.weight < 1
            || ex.weight > 1000
            || !source.continuous
                && (ex.minY < -999
                    || ex.maxY > -65
                    || Math.max(-248, Math.ceilDiv(ex.minY, 4))
                        > Math.min(-18, Math.floorDiv(ex.maxY, 4)))
            || floor == null
            || floor instanceof FallingBlock
            || floor.defaultBlockState().hasBlockEntity()
            || !floor.defaultBlockState().isSolidRender(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)
            || !floor.defaultBlockState().getFluidState().isEmpty()) {
          LOG.warn("Skipping missing or invalid cave {}", id);
          continue;
        }
        if (!possible.contains(holder) && !compatible(gen, possible, holder)) continue;
        possible.add(holder);
        accepted.add(
            new Rule(holder, source.height(ex.minY), source.height(ex.maxY), ex.weight, floor));
      }
      source.caves = new Pool(config.regionPercent, accepted, possible, true, source);
      LOG.info("Terra Profunda cave mix: {}", source.caves.floors.keySet());
    } catch (Exception e) {
      LOG.error("Cannot load {}. Using original cave mix.", path, e);
    }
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
