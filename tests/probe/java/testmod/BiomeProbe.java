package testmod;

import static testmod.Probe.require;

import descent.Strata;
import java.nio.file.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

final class BiomeProbe {
  static long sq(long n) {
    return n * n;
  }

  static long distance(Climate.ParameterPoint p, Climate.TargetPoint t) {
    return sq(p.temperature().distance(t.temperature()))
        + sq(p.humidity().distance(t.humidity()))
        + sq(p.erosion().distance(t.erosion()))
        + sq(p.continentalness().distance(t.continentalness()))
        + sq(p.depth().distance(t.depth()))
        + sq(p.weirdness().distance(t.weirdness()))
        + sq(p.offset());
  }

  static final class Ties {
    final Climate.ParameterList<net.minecraft.resources.ResourceKey<Biome>> params =
        MultiNoiseBiomeSourceParameterList.knownPresets()
            .get(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD);
    int count = 0;

    void verify(Climate.TargetPoint point, String a, String b) {
      if (a.equals(b)) return;
      long best = Long.MAX_VALUE, left = best, right = best;
      for (var pair : params.values()) {
        long d = distance(pair.getFirst(), point);
        best = Math.min(best, d);
        var name = pair.getSecond().location().toString();
        if (name.equals(a)) left = Math.min(left, d);
        if (name.equals(b)) right = Math.min(right, d);
      }
      require(
          left == best && right == best,
          "non-vanilla biome "
              + a
              + " vs "
              + b
              + " at "
              + point
              + " scores "
              + left
              + " "
              + right
              + " "
              + best);
      count++;
    }
  }

  static void regions(ServerLevel level, Strata source, Climate.Sampler climate) {
    var ops =
        level
            .registryAccess()
            .createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
    var saved = BiomeSource.CODEC.encodeStart(ops, source).getOrThrow();
    boolean modern = saved.getAsJsonObject().has("continuous_regions");
    var restored = BiomeSource.CODEC.parse(ops, saved).getOrThrow();
    require(
        saved.equals(BiomeSource.CODEC.encodeStart(ops, restored).getOrThrow()),
        "biome layout round trip");
    if (modern) {
      saved.getAsJsonObject().remove("natural_caves");
      if (saved.getAsJsonObject().has("terrain"))
        saved.getAsJsonObject().getAsJsonObject("terrain").remove("surface_openings");
      var previous = BiomeSource.CODEC.parse(ops, saved).getOrThrow();
      require(
          previous instanceof Strata s
              && !s.naturalCaves
              && s.continuous
              && saved.equals(BiomeSource.CODEC.encodeStart(ops, previous).getOrThrow()),
          "3.7.5 cave layout");
      saved.getAsJsonObject().remove("continuous_regions");
      var legacy = BiomeSource.CODEC.parse(ops, saved).getOrThrow();
      require(
          saved.equals(BiomeSource.CODEC.encodeStart(ops, legacy).getOrThrow()),
          "old biome layout must remain on disk");
    }
    for (boolean nether : new boolean[] {false, true}) {
      var found = new java.util.HashSet<String>();
      int changed = 0, edges = 0, specks = 0, vertical = 0, checks = 0;
      int[] heights =
          nether
              ? new int[] {-1808, -1872, -1936}
              : new int[] {-304, -632, -940, -1216, -1496, -1660};
      for (int y : heights) {
        int q = y >> 2;
        for (int z = -192; z < 192; z += 2)
          for (int x = -192; x < 192; x += 2) {
            var here = source.getNoiseBiome(x, q, z, climate);
            String id = here.unwrapKey().orElseThrow().location().toString();
            found.add(id);
            require(
                here.is(net.minecraft.tags.BiomeTags.IS_NETHER) == nether, "wrong domain " + id);
            int diffs = 0;
            for (int n : new int[] {-1, 1}) {
              if (!here.equals(source.getNoiseBiome(x + n, q, z, climate))) diffs++;
              if (!here.equals(source.getNoiseBiome(x, q, z + n, climate))) diffs++;
            }
            if (diffs == 4) specks++;
            changed += diffs;
            edges += 4;
            if (!here.equals(source.getNoiseBiome(x, q + 1, z, climate))) vertical++;
            checks++;
          }
      }
      System.out.println(
          "PROBE "
              + (nether ? "Nether" : "cave")
              + " layout "
              + modern
              + " horizontal edges "
              + changed
              + "/"
              + edges
              + " vertical "
              + vertical
              + "/"
              + checks
              + " isolated "
              + specks
              + " types "
              + found.size()
              + " "
              + found);
      if (modern) {
        if (nether) {
          var only =
              java.util.Set.of(
                  "minecraft:nether_wastes",
                  "minecraft:crimson_forest",
                  "minecraft:warped_forest",
                  "minecraft:soul_sand_valley",
                  "minecraft:basalt_deltas");
          require(found.equals(only), "expected only vanilla Nether biomes");
          require(
              source.possibleBiomes().stream()
                      .filter(b -> b.is(net.minecraft.tags.BiomeTags.IS_NETHER))
                      .count()
                  == 5,
              "unexpected possible Nether biome");
        } else require(found.size() == 9, "missing native cave biome");
        require(
            changed * 100 < edges * 2 && vertical * 100 < checks * 4 && specks * 1000 < checks,
            "fragmented biome edges");
      }
    }
  }

  static void lava(ServerLevel level) {
    var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
    int upper = 0, sea = 0, unsupported = 0, basins = 0, walls = 0;
    for (int cx = 11; cx <= 15; cx++)
      for (int cz = -4; cz <= 0; cz++) {
        var chunk = level.getChunk(cx, cz);
        for (int x = cx * 16; x < cx * 16 + 16; x++)
          for (int z = cz * 16; z < cz * 16 + 16; z++) {
            int run = 0;
            for (int y = -1952; y <= -1500; y++) {
              var state = chunk.getBlockState(pos.set(x, y, z));
              if (state.is(net.minecraft.world.level.block.Blocks.NETHERRACK)) {
                if (++run == 32) walls++;
              } else run = 0;
              if (!state.getFluidState().is(net.minecraft.tags.FluidTags.LAVA)) continue;
              if (y == -1920) upper++;
              if (y == -1952) sea++;
              if (y > -1777) basins++;
              if (chunk.getBlockState(pos.set(x, y - 1, z)).isAir()) {
                if (unsupported < 4) System.out.println("PROBE lava gap " + x + " " + y + " " + z);
                unsupported++;
              }
            }
          }
      }
    System.out.println(
        "PROBE site 25 chunks: sea "
            + sea
            + " raised "
            + upper
            + " higher pools "
            + basins
            + " unsupported "
            + unsupported
            + " tall netherrack "
            + walls);
    require(unsupported == 0, "lava over air");
    require(upper < 64, "elevated lava trough");
  }

  static void netherCheck(ServerLevel level, Strata source, Climate.Sampler climate) {
    var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
    var vanilla = nether.getChunkSource().getGenerator().getBiomeSource();
    var ref = nether.getChunkSource().randomState().sampler();
    int n = 0, diffs = 0;
    for (int x = -256; x <= 256; x += 4)
      for (int z = -256; z <= 256; z += 4) {
        var expected = vanilla.getNoiseBiome(x, 16, z, ref);
        for (int y : new int[] {-1780, -1860, -1952, -2024}) {
          var h = source.getNoiseBiome(x, y >> 2, z, climate);
          if (!h.equals(expected)) diffs++;
          n++;
        }
      }
    System.out.println("PROBE standalone Nether differences " + diffs + "/" + n);
    require(diffs * 1000 < n, "different Nether biome map");
  }

  static void temperatures(Strata source, Climate.Sampler climate) {
    int tested = 0;
    for (int q : new int[] {-24, -94, -203, -300, -422}) {
      var ids = new java.util.HashSet<String>();
      for (int x = -640; x < 640; x += 4)
        for (int z = -640; z < 640; z += 4) {
          var here = source.getNoiseBiome(x, q, z, climate);
          ids.add(here.unwrapKey().orElseThrow().location().toString());
          if (here.value().getBaseTemperature() < 1.5f) continue;
          for (int dx = -2; dx <= 2; dx += 2)
            for (int dy = -2; dy <= 2; dy += 2)
              for (int dz = -2; dz <= 2; dz += 2) {
                var next = source.getNoiseBiome(x + dx, q + dy, z + dz, climate);
                require(next.value().getBaseTemperature() >= .15f, "ice next to magma");
                tested++;
              }
        }
      System.out.println("PROBE temperature depth " + (q * 4) + " biomes " + ids.size());
      require(ids.size() == 9, "missing cave biome at " + q + " " + ids);
    }
    System.out.println("PROBE hot/cold guard comparisons " + tested);
    require(tested > 1000, "missing hot regions");
  }

  static void check(ServerLevel l) throws Exception {
    var access = l.registryAccess();
    var vanilla =
        access
            .registryOrThrow(Registries.WORLD_PRESET)
            .getOrThrow(WorldPresets.NORMAL)
            .overworld()
            .orElseThrow()
            .generator()
            .getBiomeSource();
    var ref =
        RandomState.create(
                access
                    .registryOrThrow(Registries.NOISE_SETTINGS)
                    .getOrThrow(NoiseGeneratorSettings.OVERWORLD),
                access.registryOrThrow(Registries.NOISE).asLookup(),
                l.getSeed())
            .sampler();
    var source = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    var climate = l.getChunkSource().randomState().sampler();
    regions(l, source, climate);
    temperatures(source, climate);
    netherCheck(l, source, climate);
    var ties = new Ties();
    int samples = 0;
    if (Files.exists(Path.of("sample.txt"))) {
      try (var reader = Files.newBufferedReader(Path.of("sample.txt"))) {
        for (String line; (line = reader.readLine()) != null; ) {
          var row = line.split(" ");
          int x = Integer.parseInt(row[0]),
              y = Integer.parseInt(row[1]),
              z = Integer.parseInt(row[2]);
          var expected = vanilla.getNoiseBiome(x, y, z, ref);
          ties.verify(
              ref.sample(x, y, z),
              expected.unwrapKey().orElseThrow().location().toString(),
              row[3]);
          samples++;
        }
      }
      System.out.println(
          "PROBE saved surface equal-score alternatives " + ties.count + " of " + samples);
      require(samples > 0, "surface biome mismatch");
    }
    ties.count = 0;
    lava(l);
    int generated = 0;
    for (int cx : new int[] {-11, -3, 0, 6})
      for (int cz : new int[] {-12, 0, 4}) {
        var c = l.getChunk(cx, cz);
        for (int x = cx * 4; x < cx * 4 + 4; x++)
          for (int z = cz * 4; z < cz * 4 + 4; z++)
            for (int y = 0; y < 80; y++) {
              var original = vanilla.getNoiseBiome(x, y, z, ref);
              ties.verify(
                  ref.sample(x, y, z),
                  original.unwrapKey().get().location().toString(),
                  c.getNoiseBiome(x, y, z).unwrapKey().get().location().toString());
              require(ref.sample(x, y, z).equals(climate.sample(x, y, z)), "altered climate");
              generated++;
            }
      }
    System.out.println(
        "PROBE fresh surface samples " + generated + " equal-score alternatives " + ties.count);
  }
}
