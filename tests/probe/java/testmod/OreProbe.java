package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.Strata;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;

final class OreProbe {
  static Block at(ChunkAccess c, int x, int y, int z) {
    return c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z).getBlock();
  }

  static void check(ServerLevel l) {
    var source = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    int low = source.integrated ? source.top() + 1 : -1994;
    Map<String, Map<String, Integer>> counts = new TreeMap<>();
    require(source.naturalCaves != Boolean.getBoolean("descentprobe.previous"), "cave version");
    boolean zinc = Boolean.getBoolean("descentprobe.zinc");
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
    var tiers =
        List.of(
            "verdite", "violet_opal", "rime", "bloodstone", "ghostglass", "sunheart", "echo_opal");
    int checkedShards = 0;
    for (int i = 0; i < 96; i++) {
      int cx = i < 16 ? 8 + i % 4 : (i * 151 % 197) - 100,
          cz = i < 16 ? 49 + i / 4 : (i * 71 % 159) - 80;
      var c = l.getChunk(cx, cz, i < 16 ? ChunkStatus.FULL : ChunkStatus.SURFACE, true);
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
            if (tiers.contains(ore)) {
              checkedShards++;
              require(tiers.get(source.bandAt(y)).equals(ore), "shard in wrong band");
            }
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
    System.out.println("PROBE depth-checked shards " + checkedShards);
    require(checkedShards > 0, "missing depth ores");
    require(counts.size() == 9, "missing biomes");
    require(open > solid / 10 && solid > open / 2 && crack > 90 && exposed > 0, "cave variety");
    if (source.naturalCaves)
      require(walls.keySet().containsAll(counts.keySet()), "missing rock " + walls);
    var expected =
        Set.of("iron", "coal", "copper", "lapis", "redstone", "diamond", "gold", "emerald");
    counts.forEach(
        (biome, totals) -> {
          var missing = new TreeSet<>(expected);
          missing.removeAll(totals.keySet());
          require(missing.isEmpty(), "missing " + missing + " in " + biome);
          require(totals.containsKey("zinc") == zinc, "unexpected zinc distribution in " + biome);
        });
    if (zinc && !source.integrated) require(under > 0, "no mod ores in lower caves");
    require(leaks == 0, "unsupported sides");
    require(water > 0 && bad == 0, "river foundations");
  }
}
