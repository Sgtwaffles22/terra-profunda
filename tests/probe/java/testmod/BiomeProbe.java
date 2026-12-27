package testmod;

import static testmod.Probe.require;

import descent.Strata;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.*;

final class BiomeProbe {
  private static final List<String> vanilla =
      List.of(
          "minecraft:nether_wastes",
          "minecraft:crimson_forest",
          "minecraft:warped_forest",
          "minecraft:soul_sand_valley",
          "minecraft:basalt_deltas");
  private static final List<String> custom =
      List.of("descent:crimson_rift", "descent:soul_catacombs", "descent:cinder_sea");
  private static final List<Block> geology =
      List.of(
          Blocks.NETHERRACK,
          Blocks.CRIMSON_NYLIUM,
          Blocks.WARPED_NYLIUM,
          Blocks.SOUL_SAND,
          Blocks.BASALT);

  static void check(ServerLevel level) {
    var source = level.getChunkSource().getGenerator().getBiomeSource();
    var climate = level.getChunkSource().randomState().sampler();
    var alternate =
        RandomState.create(
                level
                    .registryAccess()
                    .registryOrThrow(Registries.NOISE_SETTINGS)
                    .getOrThrow(NoiseGeneratorSettings.OVERWORLD),
                level.registryAccess().lookupOrThrow(Registries.NOISE),
                7291L)
            .sampler();
    var choices = new HashMap<String, ChunkPos>();
    for (int layer = 0; layer < 3; layer++) {
      var expected = new HashSet<>(vanilla);
      expected.add(custom.get(layer));
      Set<String> seen = new TreeSet<>(), second = new TreeSet<>();
      int changes = 0;
      for (int x = -120; x <= 120; x += 8)
        for (int z = -120; z <= 120; z += 8)
          for (int y = -256; y >= -494; y -= 9) {
            if (Strata.band(y * 4) != layer + 3) continue;
            String id =
                source
                    .getNoiseBiome(x, y, z, climate)
                    .unwrapKey()
                    .orElseThrow()
                    .location()
                    .toString();
            String other =
                source
                    .getNoiseBiome(x, y, z, alternate)
                    .unwrapKey()
                    .orElseThrow()
                    .location()
                    .toString();
            seen.add(id);
            second.add(other);
            if (!id.equals(other)) changes++;
          }
      require(
          seen.equals(expected) && second.equals(expected) && changes > 0,
          "invalid biome distribution " + seen + " / " + second);
      System.out.println("PROBE depth band " + layer + " on both seeds " + seen);
    }
    // Find well represented samples close to the origin before generating full chunks.
    Map<String, Integer> score = new HashMap<>();
    for (int cx = -6; cx <= 6; cx++)
      for (int cz = -6; cz <= 6; cz++) {
        Map<String, Integer> weights = new HashMap<>();
        for (int y = -252; y >= -485; y--) {
          String id =
              source
                  .getNoiseBiome(cx * 4 + 2, y, cz * 4 + 2, climate)
                  .unwrapKey()
                  .orElseThrow()
                  .location()
                  .toString();
          weights.merge(id, 1, Integer::sum);
        }
        for (var entry : weights.entrySet()) {
          int s = entry.getValue() - Math.abs(cx) - Math.abs(cz);
          if (s > score.getOrDefault(entry.getKey(), -999)) {
            score.put(entry.getKey(), s);
            choices.put(entry.getKey(), new ChunkPos(cx, cz));
          }
        }
      }
    Set<String> saved = new TreeSet<>();
    Set<Block> rock = new HashSet<>(), trees = new HashSet<>();
    for (var pos : new LinkedHashSet<>(choices.values())) {
      var c = level.getChunk(pos.x, pos.z);
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) {
          for (int y = -2000; y <= -996; y++) {
            int qx = (pos.getMinBlockX() + x) >> 2, qz = (pos.getMinBlockZ() + z) >> 2;
            var holder = c.getNoiseBiome(qx, y >> 2, qz);
            if (((x | z | y) & 3) == 0) {
              require(
                  holder.is(
                      source.getNoiseBiome(qx, y >> 2, qz, climate).unwrapKey().orElseThrow()),
                  "lookup differs from generated biome");
              if (y < -1008) saved.add(holder.unwrapKey().orElseThrow().location().toString());
            }
            if (y >= -1000) {
              var id =
                  level
                      .getBiome(new BlockPos(pos.getMinBlockX() + x, y, pos.getMinBlockZ() + z))
                      .unwrapKey()
                      .orElseThrow()
                      .location()
                      .toString();
              require(!vanilla.contains(id), "leak above Nether");
            }
            Block block = c.getSection((y + 2000) >> 4).getBlockState(x, y & 15, z).getBlock();
            if (block == Blocks.CRIMSON_STEM
                || block == Blocks.WARPED_STEM
                || block == Blocks.NETHER_WART_BLOCK
                || block == Blocks.WARPED_WART_BLOCK) trees.add(block);
            int n = geology.indexOf(block);
            if (n >= 0
                && holder.unwrapKey().orElseThrow().location().toString().equals(vanilla.get(n)))
              rock.add(block);
          }
        }
    }
    System.out.println("PROBE generated " + saved + " materials " + rock + " stems " + trees);
    require(saved.containsAll(vanilla) && saved.containsAll(custom), "missing generated biome");
    require(rock.containsAll(geology), "missing ground material");
    require(
        trees.containsAll(
            List.of(
                Blocks.CRIMSON_STEM,
                Blocks.WARPED_STEM,
                Blocks.NETHER_WART_BLOCK,
                Blocks.WARPED_WART_BLOCK)),
        "huge fungus missing");
  }
}
