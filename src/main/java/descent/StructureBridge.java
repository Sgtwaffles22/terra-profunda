package descent;

import com.google.gson.GsonBuilder;
import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Keep the owning structure set's placement, weight, generator and loot. Only adapt its altitude.
 */
public final class StructureBridge {
  private static final org.slf4j.Logger LOG = LogUtils.getLogger();
  private static final Set<String> TAGS =
      Set.of(
          "descent:nether_structures",
          "c:nether_structures",
          "c:is_nether",
          "minecraft:is_nether",
          "forge:is_nether",
          "neoforge:is_nether");

  private static final class Settings {
    boolean autoDiscover = true;
    List<String> exclude = new ArrayList<>();
    List<Extra> extra = new ArrayList<>();
  }

  private static final class Extra {
    String structure;
    int minY = -1900, maxY = -1050, chancePercent = 100;
    boolean carve = true;
  }

  public record Rule(ResourceLocation id, int minY, int maxY, int chancePercent, boolean carve) {}

  static void load(RegistryAccess access, Strata source) {
    var path = FMLPaths.CONFIGDIR.get().resolve("long-descent-structures.json");
    var rules = new LinkedHashMap<Structure, Rule>();
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Settings()), StandardOpenOption.CREATE_NEW);
      var config = gson.fromJson(Files.readString(path), Settings.class);
      var registry = access.registryOrThrow(Registries.STRUCTURE);
      var candidates = new TreeMap<ResourceLocation, Extra>();
      var placed = new HashSet<Structure>();
      for (var set : access.registryOrThrow(Registries.STRUCTURE_SET))
        for (var entry : set.structures()) placed.add(entry.structure().value());
      if (config.autoDiscover) {
        var nether =
            access
                .registryOrThrow(Registries.LEVEL_STEM)
                .get(net.minecraft.world.level.dimension.LevelStem.NETHER);
        var known = new HashSet<Holder<net.minecraft.world.level.biome.Biome>>();
        if (nether != null) known.addAll(nether.generator().getBiomeSource().possibleBiomes());
        access
            .registryOrThrow(Registries.BIOME)
            .holders()
            .filter(h -> source.undergroundNether(h) || BiomeBridge.tagged(h))
            .forEach(known::add);
        for (var h : registry.holders().toList()) {
          var s = h.value();
          if (!placed.contains(s)) continue;
          boolean tagged = h.tags().anyMatch(t -> TAGS.contains(t.location().toString()));
          if (tagged || (s.biomes().size() > 0 && s.biomes().stream().allMatch(known::contains)))
            candidates.put(h.key().location(), new Extra());
          else if (s.biomes().size() > 0
              && s.biomes().stream().anyMatch(source::cave)
              && (s.biomes().stream().allMatch(b -> source.cave(b) && !source.nativeSurface(b))
                  || h.tags()
                      .anyMatch(t -> t.location().toString().equals("descent:cave_structures")))) {
            var cave = new Extra();
            cave.minY = -940;
            cave.maxY = -120;
            candidates.put(h.key().location(), cave);
          }
        }
      }
      for (var e : config.extra) {
        var id = e == null || e.structure == null ? null : ResourceLocation.tryParse(e.structure);
        if (id == null) {
          LOG.warn("Skipping invalid Terra Profunda structure ID");
          continue;
        }
        candidates.put(id, e);
      }
      for (var id : config.exclude) candidates.remove(ResourceLocation.parse(id));
      for (var entry : candidates.entrySet()) {
        var id = entry.getKey();
        if (id.getNamespace().equals("minecraft") || id.getNamespace().equals("descent")) continue;
        var s = registry.get(id);
        var e = entry.getValue();
        boolean cave = e.minY >= -999;
        if (!source.integrated && !cave) continue;
        if (s == null
            || !placed.contains(s)
            || s.biomes().stream()
                .noneMatch(h -> cave ? source.cave(h) : source.undergroundNether(h))) {
          LOG.warn(
              "Skipping {} without a registered structure set or matching underground biome", id);
          continue;
        }
        if (e.minY < -1951
            || e.maxY > (cave ? -76 : -1001)
            || e.minY > e.maxY
            || e.chancePercent < 0
            || e.chancePercent > 100) {
          LOG.warn("Skipping {} with invalid depth or chance", id);
          continue;
        }
        rules.put(
            s,
            new Rule(id, source.height(e.minY), source.height(e.maxY), e.chancePercent, e.carve));
      }
      LOG.info(
          "Terra Profunda underground structures: {}",
          rules.values().stream().map(Rule::id).toList());
    } catch (Exception e) {
      rules.clear();
      LOG.error("Cannot read {}. Structure imports disabled.", path, e);
    }
    source.installStructures(rules);
  }

  static boolean carves(Strata source, Structure s) {
    var rule = source.rule(s);
    return rule != null && rule.carve;
  }

  public static Optional<GenerationStub> move(
      Structure structure, GenerationContext ctx, Rule rule, GenerationStub stub) {
    var pos = stub.position();
    var chunk = ctx.chunkPos();
    long seed = Terrain.hash(ctx.seed(), chunk.x, rule.id.toString().hashCode(), chunk.z);
    var random = new SplittableRandom(seed);
    if (random.nextInt(100) >= rule.chancePercent) return Optional.empty();

    // Assemble just once in the generator's native coordinates. This preserves relative
    // heights, supports pieces that reject negative starts, and lets us check the whole build.
    var builder = stub.getPiecesBuilder();
    if (builder.isEmpty()) return Optional.empty();
    var box = structure.adjustBoundingBox(builder.getBoundingBox());
    int low = Math.max(rule.minY, rule.minY + pos.getY() - box.minY());
    int high = Math.min(rule.maxY, rule.maxY + pos.getY() - box.maxY());
    if (low > high) return Optional.empty();
    // Try evenly distributed layers in a seeded order, respecting biome-specific structures.
    int span = high - low + 1, first = random.nextInt(span), attempts = Math.min(32, span);
    for (int i = 0; i < attempts; i++) {
      int y = low + (first + i * span / attempts) % span;
      var biome =
          ctx.biomeSource()
              .getNoiseBiome(pos.getX() >> 2, y >> 2, pos.getZ() >> 2, ctx.randomState().sampler());
      if (!structure.biomes().contains(biome) || !ctx.validBiome().test(biome)) continue;
      int dy = y - pos.getY();
      if (ctx.biomeSource() instanceof Strata source
          && source.hadal
          && rule.minY > source.top()
          && HadalOcean.overlaps(
              ctx.randomState().sampler(),
              box.minX(),
              box.minZ(),
              box.maxX(),
              box.maxZ(),
              box.maxY() + dy,
              source)) continue;
      shift(builder, dy);
      for (var piece : builder.build().pieces())
        if (piece.getBoundingBox().minY() < rule.minY || piece.getBoundingBox().maxY() > rule.maxY)
          return Optional.empty();
      return Optional.of(new GenerationStub(pos.offset(0, dy, 0), Either.right(builder)));
    }
    return Optional.empty();
  }

  static void shift(
      net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder builder, int dy) {
    builder.offsetPiecesVertically(dy);
    // PoolElementStructurePiece.move updates the template position but leaves the
    // absolute junction heights used by terrain blending at the original altitude.
    for (var piece : builder.build().pieces()) {
      if (piece instanceof PoolElementStructurePiece pool && !pool.getJunctions().isEmpty())
        pool.getJunctions()
            .replaceAll(
                j ->
                    new JigsawJunction(
                        j.getSourceX(),
                        j.getSourceGroundY() + dy,
                        j.getSourceZ(),
                        j.getDeltaY(),
                        j.getDestProjection()));
    }
  }

  private StructureBridge() {}
}
