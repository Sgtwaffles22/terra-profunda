package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.Heightmap;

final class AdvancedProbe {
  static void test(ServerLevel l) {
    var mode = System.getProperty("descentprobe.terrain");
    var access = l.registryAccess();
    var ops = access.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
    var source = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    var codec = BiomeSource.CODEC;
    var copy = (Strata) codec.parse(ops, codec.encodeStart(ops, source).getOrThrow()).getOrThrow();
    require(
        copy.modern == source.modern
            && copy.options.equals(source.options)
            && copy.size() == source.size(),
        "settings lost");
    require(source.modern != mode.equals("legacy"), "old world compatibility");
    require(
        source.geo.enabled == !(mode.equals("legacy") || mode.equals("living")),
        "3.5 generation compatibility");
    var custom = Geology.DEFAULT;
    for (var option : Geology.Field.values())
      custom = custom.with(option, (option.ordinal() * 15) % 205);
    require(
        custom.equals(
            Geology.CODEC
                .parse(ops, Geology.CODEC.encodeStart(ops, custom).getOrThrow())
                .getOrThrow()),
        "geology codec");
    require(
        !Geology.CODEC
            .parse(ops, com.google.gson.JsonParser.parseString("{\"faults\":201}"))
            .isSuccess(),
        "invalid geology");
    if (!source.geo.enabled)
      require(Relief.height(l.getSeed(), 241, 751, 92, source.geo) == 92, "legacy surface shifted");
    var preset = access.registryOrThrow(Registries.WORLD_PRESET);
    int count = 0;
    for (boolean integrated : new boolean[] {true, false})
      for (int size = 0; size <= 2; size++) {
        var base =
            preset
                .get(
                    ResourceLocation.parse(
                        "descent:"
                            + (size == 0 ? "hadal" : "large_oceans")
                            + (integrated ? "" : "_vanilla")))
                .createWorldDimensions();
        for (int n = 256; n <= 512; n += 64)
          for (int d = 0; d <= 2; d++) {
            var t =
                new TerrainOptions(d, 2 - d, 50 + 50 * d, d > 0, d != 1, n, false, false, custom);
            var dims = t.apply(access, base, size, integrated);
            var selected = (Strata) dims.overworld().getBiomeSource();
            require(
                selected.options.equals(t)
                    && selected.size() == size
                    && selected.integrated == integrated,
                "wrong UI settings");
            require(
                dims.get(LevelStem.OVERWORLD).get().type().is(Depth.type(integrated, n))
                    && dims.get(LevelStem.NETHER).equals(base.get(LevelStem.NETHER)),
                "dimension change");
            require(
                selected.height(-1000) == selected.top()
                    && selected.height(-999) == selected.top() + 1,
                "height mapping");
            var again =
                (Strata)
                    codec.parse(ops, codec.encodeStart(ops, selected).getOrThrow()).getOrThrow();
            require(again.options.equals(t) && again.size() == size, "codec changed options");
            count++;
          }
      }
    System.out.println("PROBE terrain settings " + count + " combinations");
    int boundary =
        switch (mode) {
          case "massive" -> -1521;
          case "deep" -> -1649;
          case "vanilla" -> -2033;
          default -> -1777;
        };
    require(Depth.netherTop(l) == boundary && Depth.matches(l), "boundary");
    var p = GuideProbe.player(l, "Explorer");
    for (int y : new int[] {boundary + 1, boundary}) {
      if (y < Depth.BEYOND) continue;
      p.setPos(8, y, 8);
      Gates.tick(p);
      require(
          Gates.unlocked(p) == (y <= boundary)
              && NetherRegion.isNether(l, new BlockPos(8, y, 8)) == (y <= boundary),
          "player crossing");
    }
    var climate = l.getChunkSource().randomState().sampler();
    int min = 64;
    BlockPos trench = null;
    for (int x = -4096; x < 4096; x += 64)
      for (int z = -4096; z < 4096; z += 64) {
        int h = HadalOcean.seabed(climate, x, z, source);
        require(h >= source.seaFloor(), "ocean depth limit");
        if (h < min) {
          min = h;
          trench = new BlockPos(x, h, z);
        }
      }
    require(min == source.seaFloor(), "missing trench " + min);
    if (mode.equals("vanilla"))
      require(
          l.getChunk(-204, 432).getHeight(Heightmap.Types.OCEAN_FLOOR, 0, 0) > -64,
          "deep ocean in vanilla");
    else {
      require(source.seaFloor() >= boundary + 49, "unsafe sea floor");
      int actual =
          l.getChunkAt(trench)
              .getHeight(Heightmap.Types.OCEAN_FLOOR, trench.getX() & 15, trench.getZ() & 15);
      require(actual >= min, "trench opening " + trench + " actual " + actual);
    }
    if (mode.equals("deep"))
      require(
          !source.options.rivers()
              && !source.options.islands()
              && !source.options.ores()
              && !source.options.biomes(),
          "disabled toggles");
    if (mode.equals("massive")) {
      require(source.size() == 2 && source.options.caves() == 2, "massive settings");
      ComplexProbe.check(l);
    }
    StorageProbe.check(l);
    System.out.println(
        "PROBE " + mode + " boundary " + boundary + " floor " + min + " saved " + source.options);
  }
}
