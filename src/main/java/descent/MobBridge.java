package descent;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Extend ordinary biome spawn lists only in the deep Overworld. */
final class MobBridge {
  private static final org.slf4j.Logger LOG = LogUtils.getLogger();
  private static final Set<String> TAGS =
      Set.of(
          "descent:nether_mobs",
          "c:nether_mobs",
          "c:is_nether",
          "minecraft:is_nether",
          "forge:is_nether",
          "neoforge:is_nether");
  private static final TagKey<EntityType<?>> BOSSES =
      TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.parse("c:bosses"));

  private static final class Settings {
    boolean autoDiscover = true;
    List<String> exclude = new ArrayList<>();
    List<Extra> extra = new ArrayList<>();
  }

  private static final class Extra {
    String entity;
    int minY = Depth.BEYOND, maxY = -1000, weight = 5, minCount = 1, maxCount = 2;
    List<String> biomes = new ArrayList<>();
  }

  // NaturalSpawner rechecks membership by object identity at the chosen pack position.
  // Each immutable rule must keep its SpawnerData for the lifetime of this world.
  private record Rule(SpawnerData data, int low, int high) {}

  private record Changes(List<SpawnerData> remove, List<Rule> add) {}

  record Pool(Map<Holder<Biome>, Map<MobCategory, Changes>> byBiome, Set<MobCategory> affected) {
    static final Pool EMPTY = new Pool(Map.of(), Set.of());
  }

  private static boolean eligible(EntityType<?> type) {
    return type != null
        && type.getCategory() != MobCategory.MISC
        && type.canSummon()
        && DefaultAttributes.hasSupplier(type)
        && !type.is(BOSSES)
        && type != EntityType.WITHER
        && type != EntityType.ENDER_DRAGON;
  }

  private static boolean thirdParty(EntityType<?> type) {
    String ns = BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace();
    return !ns.equals("minecraft") && !ns.equals("descent");
  }

  private static String name(Holder<Biome> h) {
    return h.unwrapKey().orElseThrow().location().toString();
  }

  static void load(RegistryAccess access, Strata source) {
    var path = FMLPaths.CONFIGDIR.get().resolve("long-descent-mobs.json");
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Settings()), StandardOpenOption.CREATE_NEW);
      var settings = gson.fromJson(Files.readString(path), Settings.class);
      var entities = BuiltInRegistries.ENTITY_TYPE;
      var biomes = access.registryOrThrow(Registries.BIOME);
      var targets =
          biomes
              .holders()
              .filter(source::undergroundNether)
              .sorted(Comparator.comparing(MobBridge::name))
              .toList();
      var nativeTypes = new HashSet<EntityType<?>>();
      var additions = new LinkedHashMap<Holder<Biome>, Map<EntityType<?>, Rule>>();
      for (var h : targets) {
        additions.put(h, new LinkedHashMap<>());
        for (var cat : MobCategory.values())
          for (var data : h.value().getMobSettings().getMobs(cat).unwrap())
            if (thirdParty(data.type) && eligible(data.type)) nativeTypes.add(data.type);
      }
      if (settings.autoDiscover) {
        for (var h : targets) {
          var rules = additions.get(h);
          for (String donor : Strata.DONORS.getOrDefault(name(h), List.of())) {
            var original = biomes.get(ResourceLocation.parse(donor)).getMobSettings();
            for (var cat : MobCategory.values())
              for (var data : original.getMobs(cat).unwrap())
                if (nativeTypes.contains(data.type)
                    && data.type.getCategory() == cat
                    && data.getWeight().asInt() > 0)
                  rules.merge(
                      data.type,
                      new Rule(data, Depth.BEYOND, source.top()),
                      (a, b) -> a.data.getWeight().asInt() >= b.data.getWeight().asInt() ? a : b);
          }
        }
        // A tag supplies a fallback for pack authors whose entity has no Nether spawn list.
        entities
            .holders()
            .filter(h -> h.tags().anyMatch(t -> TAGS.contains(t.location().toString())))
            .sorted(Comparator.comparing(h -> h.key().location()))
            .forEach(
                h -> {
                  var type = h.value();
                  if (!thirdParty(type) || !eligible(type) || nativeTypes.contains(type)) return;
                  var rule = new Rule(new SpawnerData(type, 5, 1, 2), Depth.BEYOND, source.top());
                  for (var rules : additions.values()) rules.put(type, rule);
                });
      }
      var replace = new HashSet<EntityType<?>>();
      for (var ex : settings.extra) {
        var id = ex == null || ex.entity == null ? null : ResourceLocation.tryParse(ex.entity);
        var type = id == null ? null : entities.getOptional(id).orElse(null);
        if (!eligible(type)
            || ex.minY < Depth.BEYOND
            || ex.maxY > -1000
            || ex.minY > ex.maxY
            || ex.weight < 1
            || ex.weight > 1000
            || ex.minCount < 1
            || ex.maxCount < ex.minCount
            || ex.maxCount > 32
            || ex.biomes == null) {
          LOG.warn("Skipping invalid or unavailable Terra Profunda mob {}", id);
          continue;
        }
        var matches =
            targets.stream()
                .filter(
                    h ->
                        ex.biomes.isEmpty()
                            || ex.biomes.contains(name(h))
                            || h.tags().anyMatch(t -> ex.biomes.contains("#" + t.location())))
                .toList();
        if (matches.isEmpty()) {
          LOG.warn("No eligible Nether biome for {}", id);
          continue;
        }
        replace.add(type);
        var rule =
            new Rule(
                new SpawnerData(type, ex.weight, ex.minCount, ex.maxCount),
                source.height(ex.minY),
                source.height(ex.maxY));
        for (var rules : additions.values()) rules.remove(type);
        for (var h : matches) additions.get(h).put(type, rule);
      }
      for (String key : settings.exclude) {
        var id = ResourceLocation.tryParse(key);
        var type = id == null ? null : entities.getOptional(id).orElse(null);
        if (type == null) continue;
        replace.add(type);
        for (var rules : additions.values()) rules.remove(type);
      }

      var result = new HashMap<Holder<Biome>, Map<MobCategory, Changes>>();
      var imported = new TreeSet<String>();
      for (var h : targets) {
        var changes = new EnumMap<MobCategory, Changes>(MobCategory.class);
        for (var cat : MobCategory.values()) {
          var base = h.value().getMobSettings().getMobs(cat).unwrap();
          var remove = base.stream().filter(d -> replace.contains(d.type)).toList();
          var add = new ArrayList<Rule>();
          for (var r : additions.get(h).values()) {
            var type = r.data.type;
            if (type.getCategory() != cat
                || (!replace.contains(type) && base.stream().anyMatch(d -> d.type == type)))
              continue;
            add.add(r);
            imported.add(entities.getKey(type).toString());
          }
          if (!remove.isEmpty() || !add.isEmpty())
            changes.put(cat, new Changes(remove, List.copyOf(add)));
        }
        if (!changes.isEmpty()) result.put(h, Map.copyOf(changes));
      }
      var affected = EnumSet.noneOf(MobCategory.class);
      for (var categories : result.values()) affected.addAll(categories.keySet());
      source.mobs = new Pool(Map.copyOf(result), Collections.unmodifiableSet(affected));
      LOG.info(
          "Terra Profunda Nether mobs: added or overridden {}, already registered {}",
          imported,
          nativeTypes.stream().map(t -> entities.getKey(t).toString()).sorted().toList());
    } catch (Exception e) {
      source.mobs = Pool.EMPTY;
      LOG.error("Cannot read {}. Keeping native spawn lists.", path, e);
    }
  }

  static void potential(LevelEvent.PotentialSpawns event) {
    int y = event.getPos().getY();
    if (y > -1000
        || y < Depth.BEYOND
        || !(event.getLevel() instanceof ServerLevel level)
        || y < level.getMinBuildHeight()
        || !Gates.integrated(level)
        || y > Depth.netherTop(level)) return;
    var pool = ((Strata) level.getChunkSource().getGenerator().getBiomeSource()).mobs;
    // Most packs only modify a few categories. Avoid a second fuzzy biome
    // lookup for every unrelated ambient, water or creature spawn attempt.
    var cat = event.getMobCategory();
    if (!pool.affected.contains(cat)) return;
    var biome = level.getBiome(event.getPos());
    var categories = pool.byBiome.get(biome);
    if (categories == null) return;
    var changes = categories.get(cat);
    if (changes == null) return;
    // Structure overrides (including fortresses) have their own lists. Empty immutable
    // lists can share identity, so also check explicit suppression inside structures.
    var original = event.getSpawnerDataList();
    if (original != biome.value().getMobSettings().getMobs(cat).unwrap()) return;
    if (original.isEmpty()) {
      var manager = level.structureManager();
      for (var structure : manager.getAllStructuresAt(event.getPos()).keySet()) {
        var override = structure.spawnOverrides().get(cat);
        if (override == null) continue;
        var start =
            override.boundingBox() == StructureSpawnOverride.BoundingBoxType.PIECE
                ? manager.getStructureWithPieceAt(event.getPos(), structure)
                : manager.getStructureAt(event.getPos(), structure);
        if (start.isValid()) return;
      }
    }
    for (var d : changes.remove) event.removeSpawnerData(d);
    for (var r : changes.add)
      if (y >= r.low && y <= r.high && r.data.type.isEnabled(level.enabledFeatures()))
        event.addSpawnerData(r.data);
  }

  private MobBridge() {}
}
