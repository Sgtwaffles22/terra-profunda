package descent;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.placement.*;

/**
 * Reuse the installed placed features, including height providers and native ore geometry. The
 * reference range is a normal Overworld's bottom 128 blocks, or one Nether.
 */
public final class DeepOres {
  private DeepOres() {}

  private static final Set<String> CAVES =
      Set.of(
          "ore_coal_lower",
          "ore_iron_middle",
          "ore_iron_small",
          "ore_gold",
          "ore_gold_lower",
          "ore_redstone",
          "ore_redstone_lower",
          "ore_diamond",
          "ore_diamond_medium",
          "ore_diamond_large",
          "ore_diamond_buried",
          "ore_lapis",
          "ore_lapis_buried",
          "ore_copper",
          "ore_emerald");
  private static final Set<String> NETHER =
      Set.of(
          "ore_gold_nether",
          "ore_quartz_nether",
          "ore_gold_deltas",
          "ore_quartz_deltas",
          "ore_ancient_debris_large",
          "ore_debris_small");

  // Apply a guard to individual voxels in both of Minecraft's ore features. A feature
  // centered inside the band can reach outside the cave region by several blocks.
  public static final class Bounded extends OreConfiguration {
    public final int minY, maxY;

    Bounded(OreConfiguration c, int low, int high) {
      super(c.targetStates, c.size, c.discardChanceOnAirExposure);
      minY = low;
      maxY = high;
    }
  }

  public interface CountSampler {
    int descent$count(RandomSource random, BlockPos point);
  }

  public interface HeightSampler {
    HeightProvider descent$provider();
  }

  private static final ResourceLocation CREATE_GATE =
      ResourceLocation.parse("create:config_filter");

  // Only replay position-independent gates. A spatial predicate evaluated in
  // the reference slice would inspect the wrong rock or water column.
  private static boolean compatible(PlacementModifier m) {
    return m instanceof CountPlacement
        || m instanceof InSquarePlacement
        || m instanceof HeightRangePlacement
        || m instanceof RarityFilter
        || (m instanceof PlacementFilter
            && CREATE_GATE.equals(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE.getKey(m.type())));
  }

  private record Entry(
      ResourceLocation key,
      PlacedFeature placed,
      Bounded config,
      boolean scatter,
      boolean nether,
      int delta,
      List<PlacementModifier> modifiers) {}

  static final class Plan {
    final List<OreBridge.Rule> inputs;
    final List<Entry> entries = new ArrayList<>();
    final Map<PlacedFeature, Entry> managed = new IdentityHashMap<>();
    final List<OreBridge.Rule> extras = new ArrayList<>();

    Plan(RegistryAccess access, Strata source, List<OreBridge.Rule> rules) {
      inputs = rules;
      Set<Block> candidates = new HashSet<>(), imported = new HashSet<>();
      if (source.options.ores())
        for (var rule : rules) if (rule.automatic()) candidates.addAll(rule.blocks());
      var registry = access.registryOrThrow(Registries.PLACED_FEATURE);
      var active = Collections.newSetFromMap(new IdentityHashMap<PlacedFeature, Boolean>());
      if (!candidates.isEmpty())
        for (var biome : source.possibleBiomes())
          for (var stage : biome.value().getGenerationSettings().features())
            for (var holder : stage) active.add(holder.value());
      for (var id : registry.keySet().stream().sorted().toList()) {
        var pf = registry.get(id);
        if (pf == null) continue;
        var feature = pf.feature().value();
        if (!(feature.config() instanceof OreConfiguration ore)) continue;
        boolean nether = NETHER.contains(id.getPath());
        boolean vanilla = id.getNamespace().equals("minecraft");
        // Registered ores must never leak into the tag-only fallback, even
        // when one variant is excluded or the native placement is disabled.
        if (!vanilla) for (var target : ore.targetStates) imported.add(target.state.getBlock());
        if (feature.feature() != Feature.ORE && feature.feature() != Feature.SCATTERED_ORE
            || ore.size < 1
            || ore.size > 32) continue;
        if (vanilla) {
          if (!nether && !CAVES.contains(id.getPath())) continue;
        } else {
          if (ore.targetStates.isEmpty()
              || ore.targetStates.stream().anyMatch(t -> !candidates.contains(t.state.getBlock())))
            continue;
          if (!active.contains(pf)) continue;
          nether =
              rules.stream()
                  .anyMatch(
                      r ->
                          r.automatic()
                              && !r.autoCave()
                              && r.blocks().contains(ore.targetStates.getFirst().state.getBlock()));
        }
        if (nether && !source.integrated) continue;
        var modifiers = pf.placement().stream().filter(m -> !(m instanceof BiomeFilter)).toList();
        if (modifiers.stream().noneMatch(m -> m instanceof HeightRangePlacement)
            || !modifiers.stream().allMatch(DeepOres::compatible)) continue;
        int low = nether ? Depth.BEYOND + 6 : source.integrated ? source.top() + 1 : -1993;
        int high = nether ? source.top() : -65;
        int delta =
            !vanilla || !nether
                ? 0
                : id.getPath().endsWith("_deltas") ? 1 : id.getPath().endsWith("_nether") ? -1 : 0;
        var entry =
            new Entry(
                id,
                pf,
                new Bounded(ore, low, high),
                feature.feature() == Feature.SCATTERED_ORE,
                nether,
                delta,
                modifiers);
        if (managed.putIfAbsent(pf, entry) == null) entries.add(entry);
      }
      if (source.options.ores())
        for (var rule : rules) {
          if (!rule.automatic()) extras.add(rule);
          else {
            var blocks = rule.blocks().stream().filter(b -> !imported.contains(b)).toList();
            if (!blocks.isEmpty())
              extras.add(
                  new OreBridge.Rule(
                      blocks,
                      rule.low(),
                      rule.high(),
                      rule.attempts(),
                      rule.size(),
                      rule.autoCave(),
                      true));
          }
        }
    }
  }

  static Plan plan(RegistryAccess access, Strata source) {
    var latest = OreBridge.rules;
    var plan = source.orePlan;
    if (plan != null && plan.inputs == latest) return plan;
    synchronized (source) {
      plan = source.orePlan;
      if (plan == null || plan.inputs != latest)
        source.orePlan = plan = new Plan(access, source, latest);
      return plan;
    }
  }

  private static final class Slice extends PlacementContext {
    final boolean nether;

    Slice(WorldGenLevel level, ChunkGenerator gen, Entry entry) {
      super(level, gen, Optional.of(entry.placed));
      nether = entry.nether;
    }

    public int getMinGenY() {
      return nether ? 0 : -64;
    }

    public int getGenDepth() {
      return nether ? 128 : 384;
    }

    public int getMinBuildHeight() {
      return getMinGenY();
    }
  }

  // Keep ordinary Overworld placements anchored to Minecraft’s original
  // bottom instead of letting relative offsets migrate down to Y -2032.
  public static PlacementContext surface(PlacementContext ctx) {
    if (ctx instanceof Slice
        || ctx.getLevel() instanceof DistantWork.Region
        || !(ctx.getLevel() instanceof WorldGenRegion)
        || !(ctx.generator().getBiomeSource() instanceof Strata source)
        || ctx.topFeature().isEmpty()
        || !Depth.supported(ctx.getMinBuildHeight())) return null;
    var plan = source.orePlan;
    var entry = plan == null ? null : plan.managed.get(ctx.topFeature().get());
    return entry == null ? null : new Slice(ctx.getLevel(), ctx.generator(), entry);
  }

  private static void positions(
      Entry entry,
      Slice context,
      RandomSource random,
      int index,
      BlockPos point,
      Consumer<BlockPos> sink) {
    if (index == entry.modifiers.size()) {
      sink.accept(point);
      return;
    }
    var modifier = entry.modifiers.get(index);
    // Vanilla RepeatingPlacement samples count exactly once and emits the same point
    // each time. Preserve that order and let any custom subclass run its own stream.
    if (DeepSections.ENABLED
        && modifier.getClass() == CountPlacement.class
        && modifier instanceof CountSampler count) {
      int attempts = count.descent$count(random, point);
      for (int i = 0; i < attempts; ++i) positions(entry, context, random, index + 1, point, sink);
      return;
    }
    // Avoid allocating two streams and intermediate positions for each
    // candidate (including 100 emerald attempts per band).
    if (modifier instanceof InSquarePlacement
        && index + 1 < entry.modifiers.size()
        && entry.modifiers.get(index + 1) instanceof HeightSampler height) {
      int x = point.getX() + random.nextInt(16), z = point.getZ() + random.nextInt(16);
      int y = height.descent$provider().sample(random, context);
      if (y >= context.getMinGenY() && y < context.getMinGenY() + 128)
        positions(entry, context, random, index + 2, new BlockPos(x, y, z), sink);
      return;
    }
    modifier
        .getPositions(context, random, point)
        .forEach(pos -> positions(entry, context, random, index + 1, pos, sink));
  }

  private static void run(
      WorldGenLevel world,
      ChunkGenerator gen,
      ChunkAccess chunk,
      Plan plan,
      BlockPos origin,
      int bottom,
      int top,
      boolean nether,
      double scale,
      Map<String, Double> counts) {
    if (scale <= 0) return;
    int reference = nether ? 0 : -64;
    long seed = Terrain.hash(world.getSeed(), origin.getX(), bottom, origin.getZ());
    for (var entry : plan.entries) {
      if (entry.nether != nether) continue;
      var random = RandomSource.create(seed ^ (long) entry.key.hashCode() * 0x9e3779b97f4a7c15L);
      var context = new Slice(world, gen, entry);
      for (int base = bottom; base <= top; base += 128) {
        int offset = base - reference;
        int start = Math.max(base, entry.config.minY);
        int end = Math.min(base + 127, top);
        if (counts != null) {
          start = base;
          end = base + 127;
        }
        final int lo = start, hi = end;
        positions(
            entry,
            context,
            random,
            0,
            origin,
            pos -> {
              int y = pos.getY() + offset;
              // Never clamp the tails of a vanilla trapezoid to a band boundary.
              if (y < lo || y > hi) return;
              if (entry.delta != 0) {
                boolean delta =
                    chunk != null
                        && chunk
                            .getNoiseBiome(pos.getX() >> 2, y >> 2, pos.getZ() >> 2)
                            .is(Biomes.BASALT_DELTAS);
                if (delta != (entry.delta == 1)) return;
              }
              if (counts != null) {
                counts.merge(entry.key.toString(), 1., Double::sum);
                return;
              }
              if (world.isOutsideBuildHeight(y)) return;
              for (double weight = scale; weight > 0; weight--) {
                if (weight < 1 && random.nextDouble() >= weight) break;
                var target =
                    weight == scale
                        ? pos.atY(y)
                        : origin.offset(random.nextInt(16), y, random.nextInt(16));
                (entry.scatter ? Feature.SCATTERED_ORE : Feature.ORE)
                    .place(entry.config, world, gen, random, target);
              }
            });
      }
    }
  }

  public static void decorate(
      WorldGenRegion region, ChunkGenerator gen, ChunkAccess chunk, Strata source) {
    double scale = source.geo.scale(Geology.Field.ORES);
    var plan = plan(region.registryAccess(), source);
    var origin = chunk.getPos().getBlockAt(0, 0, 0);
    int low = source.integrated ? source.top() + 1 : -1993;
    // Align the last band with Y -65. Only a partial band can meet the Nether.
    int start = -64 - 128 * Math.ceilDiv(-64 - low, 128);
    run(region, gen, chunk, plan, origin, start, -65, false, scale, null);
    if (source.integrated)
      run(
          region,
          gen,
          chunk,
          plan,
          origin,
          chunk.getMinBuildHeight(),
          source.top(),
          true,
          scale,
          null);
  }

  public static Map<String, Double> sample(ServerLevel level, boolean nether, int bands) {
    if (bands <= 0 || bands > 4096) throw new IllegalArgumentException("bands");
    var generator = level.getChunkSource().getGenerator();
    var plan = plan(level.registryAccess(), (Strata) generator.getBiomeSource());
    var result = new TreeMap<String, Double>();
    run(level, generator, null, plan, BlockPos.ZERO, 0, 128 * bands - 1, nether, 1, result);
    result.replaceAll((id, n) -> n / bands);
    return result;
  }
}
