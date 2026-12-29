package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.DeepOres;
import descent.Strata;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;

final class OreProbe {
  private static final int BANDS = 1024;
  private static final Set<String> EXPECTED =
      Set.of("iron", "coal", "copper", "lapis", "redstone", "diamond", "gold", "emerald");

  // Expected accepted centers in the virtual [-64, 63] slice. A vanilla trapezoid
  // with no plateau samples the sum of two independent inclusive uniforms.
  private static void rate(Map<String, Double> samples, String id, int attempts, double fraction) {
    double actual = samples.getOrDefault(id, 0.);
    double expected = attempts * fraction;
    double tolerance = 5 * Math.sqrt(expected * (1 - fraction) / BANDS) + 1.e-8;
    require(
        Double.isFinite(actual) && Math.abs(actual - expected) <= tolerance,
        id + " expected " + expected + " +/- " + tolerance + " centers, got " + actual);
  }

  private static void benchmark(ServerLevel level, boolean integrated, boolean zinc) {
    var overworld = DeepOres.sample(level, false, BANDS);
    System.out.println("PROBE Overworld centers per 128 blocks " + new TreeMap<>(overworld));
    rate(overworld, "minecraft:ore_coal_lower", 20, 64. * 65 / (2 * 97 * 97));
    rate(overworld, "minecraft:ore_iron_middle", 10, 1);
    rate(overworld, "minecraft:ore_iron_small", 10, 128. / 137);
    rate(overworld, "minecraft:ore_gold", 4, 1);
    rate(overworld, "minecraft:ore_gold_lower", 1, .5);
    rate(overworld, "minecraft:ore_redstone", 4, 1);
    rate(overworld, "minecraft:ore_redstone_lower", 8, 17. / 33);
    rate(overworld, "minecraft:ore_diamond", 7, 41. / 81);
    rate(overworld, "minecraft:ore_diamond_medium", 2, 1);
    rate(overworld, "minecraft:ore_diamond_large", 1, 41. / (81 * 9));
    rate(overworld, "minecraft:ore_diamond_buried", 4, 41. / 81);
    rate(overworld, "minecraft:ore_lapis", 2, 1);
    rate(overworld, "minecraft:ore_lapis_buried", 4, 128. / 129);
    rate(overworld, "minecraft:ore_copper", 16, 1 - 49. * 50 / (2 * 65 * 65));
    rate(overworld, "minecraft:ore_emerald", 100, 80. * 81 / (2 * 249 * 249));
    rate(overworld, "create:zinc_ore", zinc ? 8 : 0, 127. / 134);
    for (var id :
        List.of(
            "ore_coal_upper",
            "ore_iron_upper",
            "ore_gold_extra",
            "ore_copper_large",
            "ore_gold_nether",
            "ore_quartz_nether")) rate(overworld, "minecraft:" + id, 0, 0);
    if (integrated) {
      var nether = DeepOres.sample(level, true, BANDS);
      System.out.println("PROBE Nether centers per 128 blocks " + new TreeMap<>(nether));
      rate(nether, "minecraft:ore_gold_nether", 10, 1);
      rate(nether, "minecraft:ore_quartz_nether", 16, 1);
      rate(nether, "minecraft:ore_ancient_debris_large", 1, 1);
      rate(nether, "minecraft:ore_debris_small", 1, 1);
      rate(nether, "create:zinc_ore", 0, 0);
      rate(nether, "minecraft:ore_diamond", 0, 0);
    }
    System.out.println("PROBE native placement rates passed for " + BANDS + " bands");
  }

  static Block at(ChunkAccess c, int x, int y, int z) {
    return c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z).getBlock();
  }

  private static void compareCounts(ServerLevel l) {
    var ctx = new PlacementContext(l, l.getChunkSource().getGenerator(), Optional.empty());
    var nativeRandom = RandomSource.create(1234567);
    var directRandom = RandomSource.create(1234567);
    var point = new BlockPos(16, -128, -32);
    for (var placement : List.of(CountPlacement.of(8), CountPlacement.of(UniformInt.of(0, 16)))) {
      var fast = (DeepOres.CountSampler) placement;
      for (int i = 0; i < 512; ++i) {
        var iter = placement.getPositions(ctx, nativeRandom, point).iterator();
        int n = fast.descent$count(directRandom, point);
        for (int j = 0; j < n; ++j) {
          require(iter.hasNext() && iter.next().equals(point), "placement order");
          require(nativeRandom.nextLong() == directRandom.nextLong(), "ore random state");
        }
        require(!iter.hasNext(), "placement count");
      }
    }
    System.out.println("PROBE 1024 ore counts and random sequences match native placements");
  }

  static void check(ServerLevel l) {
    compareCounts(l);
    var source = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    int low = source.integrated ? source.top() + 1 : -1994;
    Map<String, Map<String, Integer>> counts = new TreeMap<>();
    require(source.naturalCaves != Boolean.getBoolean("descentprobe.previous"), "cave version");
    boolean zinc = Boolean.getBoolean("descentprobe.zinc");
    benchmark(l, source.integrated, zinc);
    int netherGold = 0, quartz = 0, debris = 0;
    int water = 0,
        bad = 0,
        deep = 0,
        falls = 0,
        under = 0,
        open = 0,
        solid = 0,
        crack = 0,
        exposed = 0,
        leaks = 0;
    Map<String, Integer> walls = new TreeMap<>();
    var registry = BuiltInRegistries.BLOCK;
    var ores = new IdentityHashMap<Block, String>();
    for (var id : registry.keySet())
      if (id.getPath().endsWith("_ore"))
        ores.put(registry.get(id), id.getPath().replace("deepslate_", "").replace("_ore", ""));
    // The first 16 full chunks cover both sides of river crossings. Native ores
    // decorate after the surface pass. Sample dispersed FEATURES chunks for rarer biomes.
    for (int i = 0; i < 48; i++) {
      int cx = i < 16 ? 8 + i % 4 : (i * 151 % 197) - 100,
          cz = i < 16 ? 49 + i / 4 : (i * 71 % 159) - 80;
      var c = l.getChunk(cx, cz, i < 16 ? ChunkStatus.FULL : ChunkStatus.FEATURES, true);
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) {
          for (int level : new int[] {-264, -762, -1304, -1030, -437}) {
            if (level == -437) {
              while (level >= -500 && at(c, x, level, z) != WATER) level--;
              if (level < -500) continue;
            }
            if (at(c, x, level, z) != WATER) continue;
            int base = level;
            while (at(c, x, base, z) == WATER) base--;
            Block floor = at(c, x, base, z);
            if (floor != CLAY && floor != TUFF) continue;
            water++;
            if (i < 16 && level == -1304) deep++;
            for (int dy = 0; dy <= 7; dy++)
              if (!at(c, x, base - dy, z).defaultBlockState().isSolid()) {
                bad++;
                break;
              }
            if (at(c, x, level + 1, z) == WATER) {
              falls++;
              int y = level + 1;
              while (y < level + 50 && at(c, x, y, z) == WATER) y++;
              require(at(c, x, y, z).defaultBlockState().isSolid(), "floating waterfall");
            }
            for (int y = level; y > base; y--) {
              if (i < 16) {
                if (x == 0 && cx > 8 && at(l.getChunk(cx - 1, cz), 15, y, z) == AIR) leaks++;
                if (x == 15 && cx < 11 && at(l.getChunk(cx + 1, cz), 0, y, z) == AIR) leaks++;
                if (z == 0 && cz > 49 && at(l.getChunk(cx, cz - 1), x, y, 15) == AIR) leaks++;
                if (z == 15 && cz < 52 && at(l.getChunk(cx, cz + 1), x, y, 0) == AIR) leaks++;
              }
              if ((x > 0 && at(c, x - 1, y, z) == AIR)
                  || (x < 15 && at(c, x + 1, y, z) == AIR)
                  || (z > 0 && at(c, x, y, z - 1) == AIR)
                  || (z < 15 && at(c, x, y, z + 1) == AIR)) leaks++;
            }
          }
          if (source.integrated)
            for (int y = l.getMinBuildHeight(); y <= source.top(); y++) {
              Block b = at(c, x, y, z);
              if (b == NETHER_GOLD_ORE) netherGold++;
              else if (b == NETHER_QUARTZ_ORE) quartz++;
              else if (b == ANCIENT_DEBRIS) debris++;
              else if (ores.containsKey(b)) {
                String ore = ores.get(b);
                require(
                    !EXPECTED.contains(ore) && !ore.equals("zinc"),
                    "Overworld ore " + ore + " in integrated Nether at " + y);
              }
            }
          int air = 0;
          for (int y = low; y < -72; y++) {
            Block block = at(c, x, y, z);
            require(
                block != NETHER_GOLD_ORE && block != NETHER_QUARTZ_ORE && block != ANCIENT_DEBRIS,
                "Nether ore in caves");
            if (block == AIR) {
              open++;
              crack = Math.max(crack, ++air);
              continue;
            }
            solid++;
            String ore = ores.get(block);
            if (air > 0 && ore != null) exposed++;
            air = 0;
            if (block == DEEPSLATE && (y & 7) == 0) {
              var key =
                  c.getNoiseBiome((cx << 2) + (x >> 2), y >> 2, (cz << 2) + (z >> 2))
                      .unwrapKey()
                      .orElseThrow()
                      .location();
              walls.merge(key.getPath(), 1, Integer::sum);
            }
            if (ore == null) continue;
            if (y < source.top() && ore.equals("zinc")) under++;
            var id =
                c.getNoiseBiome((cx << 2) + (x >> 2), y >> 2, (cz << 2) + (z >> 2))
                    .unwrapKey()
                    .orElseThrow()
                    .location();
            if (!id.getNamespace().equals("descent")) continue;
            counts.computeIfAbsent(id.getPath(), k -> new TreeMap<>()).merge(ore, 1, Integer::sum);
          }
        }
      if (i == 15)
        System.out.println(
            "PROBE crossing water=" + deep + " all water=" + water + " unsupported=" + bad);
    }
    counts.forEach((k, v) -> System.out.println("PROBE " + k + " " + v));
    System.out.println(
        "PROBE total water=" + water + " unsupported=" + bad + " waterfalls=" + falls);
    System.out.println(
        "PROBE open="
            + open
            + " solid="
            + solid
            + " longest opening="
            + crack
            + " leaks="
            + leaks
            + " exposed="
            + exposed
            + " deep zinc="
            + under);
    if (source.integrated) {
      System.out.println(
          "PROBE integrated gold=" + netherGold + " quartz=" + quartz + " debris=" + debris);
      require(netherGold > 0 && quartz > 0 && debris > 0, "missing integrated ores");
    }
    require(counts.size() == 9, "missing biomes");
    require(open > solid / 10 && solid > open / 2 && crack > 90 && exposed > 0, "cave variety");
    if (source.naturalCaves)
      require(walls.keySet().containsAll(counts.keySet()), "missing rock " + walls);
    counts.forEach(
        (biome, totals) -> {
          var missing = new TreeSet<>(EXPECTED);
          missing.removeAll(totals.keySet());
          require(missing.isEmpty(), "missing " + missing + " in " + biome);
          require(totals.containsKey("zinc") == zinc, "unexpected zinc distribution in " + biome);
        });
    if (zinc && !source.integrated) require(under > 0, "no mod ores in lower caves");
    require(leaks == 0, "unsupported sides");
    require(water > 0 && bad == 0, "river foundations");
  }
}
