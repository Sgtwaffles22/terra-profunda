package testmod;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import terra.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/** Check in a disposable seed 0, default Ascension world. */
public final class UntamedProbe {
  private static void check(boolean ok, String why) {
    if (!ok) throw new AssertionError(why);
  }

  public static void verify(ServerLevel l) {
    var source = l.getChunkSource();
    var state = source.randomState();
    var c = state.sampler();
    var gen = source.getGenerator();
    var strata = (Strata) gen.getBiomeSource();
    var model = strata.mountains;
    var options = strata.options.mountains().orElseThrow();
    System.out.println("PROBE model " + options + " seed " + l.getSeed());
    check(options.untamed().equals(Landforms.DEFAULT), "rates");
    var old =
        MountainOptions.CODEC
            .parse(
                JsonOps.INSTANCE,
                JsonParser.parseString(
                    "{\"alpine\":true,\"living\":true,\"highlands\":true,\"erosion\":true,\"river_banks\":true,\"natural_valleys\":true}"))
            .getOrThrow();
    check(old.untamed().equals(Landforms.OFF), "legacy");
    var low =
        new Ascension(
            new MountainOptions(
                256, 100, 100, 220, false, false, new Landforms(100, 100, 100, 100)),
            model.generation);
    var original = new Ascension(old);
    var codec = MountainOptions.CODEC;
    check(
        options.equals(
            codec
                .parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, options).getOrThrow())
                .getOrThrow()),
        "world round-trip");
    for (int setting = 0; setting < 4; setting++) {
      var only =
          new Landforms(
              setting == 0 ? 100 : 0,
              setting == 1 ? 100 : 0,
              setting == 2 ? 100 : 0,
              setting == 3 ? 100 : 0);
      var custom = new MountainOptions(500, 100, 100, 300, true, true, only);
      check(
          custom.equals(
              codec
                  .parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, custom).getOrThrow())
                  .getOrThrow()),
          "independent slider");
      var sampler = new Ascension(custom, model.generation);
      int matched = 0;
      for (int cz = -4096; cz < 4096; cz += 64)
        for (int cx = -4096; cx < 4096; cx += 64) {
          int t = sampler.profile(c, cx, cz).feature();
          if (t == 0 || t == 27) continue;
          check(
              (t <= 4 || t == 18 || t == 19
                      ? 0
                      : t <= 8 || t == 21 || t >= 23 && t <= 25
                          ? 1
                          : t <= 13 || t == 22 || t == 26 ? 2 : 3)
                  == setting,
              "disabled feature " + t);
          matched++;
        }
      check(matched > 0, "enabled group " + setting);
      System.out.println("PROBE group " + setting + " isolated " + matched);
    }
    check(model.generation == TerrainOptions.CURRENT, "generation");
    check(
        TerrainOptions.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{}"))
                .getOrThrow()
                .generation()
            == 0,
        "legacy terrain");
    int[] counts = new int[32];
    BlockPos[] found = new BlockPos[32];
    int wet = 0;
    for (int z = -4608; z <= 4608; z += 16)
      for (int x = -4608; x <= 4608; x += 16) {
        var p = model.profile(c, x, z);
        if (((x + z) & 255) == 0) {
          var q = low.profile(c, x, z);
          check(q.surface() <= 256 && q.archRoof() == 0 && q.feature() != 6, "low settings");
          check(original.profile(c, x, z).feature() == 0, "compat");
        }
        check(p.surface() <= 500, "ceiling");
        int type = p.feature();
        if (type == 5 && p.archRoof() > 0) type = 17;
        counts[type]++;
        if (type == 0) continue;
        if (found[type] == null
            || x * x + z * z
                < found[type].getX() * found[type].getX()
                    + found[type].getZ() * found[type].getZ()) {
          if (type == 13 && p.archRoof() == 0) continue;
          if (p.inlet()) {
            // The inlet only excavates land. Below native water, the generator
            // leaves the biome's existing seabed and its surface rules alone.
            var nativeBox = net.minecraft.world.level.LevelHeightAccessor.create(-64, 384);
            if (gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, nativeBox, state) <= 63)
              continue;
          }
          found[type] = new BlockPos(x, p.bed(), z);
        }
      }
    System.out.println("PROBE types " + java.util.Arrays.toString(counts));
    for (int i = 1; i < found.length; i++)
      System.out.println(
          "PROBE site "
              + i
              + " "
              + found[i]
              + (found[i] == null ? "" : model.profile(c, found[i].getX(), found[i].getZ())));
    for (int i : new int[] {12, 2, 7, 17, 6, 13, 9, 3, 15, 19, 20, 21, 22, 23, 24, 25}) {
      var pos = found[i];
      check(pos != null, "site " + i);
      int x = pos.getX(), z = pos.getZ();
      var p = model.profile(c, x, z);
      var col = gen.getBaseColumn(x, z, l, state);
      var carved = l.getChunk(x >> 4, z >> 4,
          net.minecraft.world.level.chunk.status.ChunkStatus.CARVERS, true).getBlockState(pos);
      var real = l.getBlockState(pos);
      if (i == 12) {
        var bounds = net.minecraft.world.level.LevelHeightAccessor.create(-64, 384);
        int base = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, bounds, state) - 1;
        System.out.println("PROBE stack base=" + base + " carved=" + carved + " decorated=" + real
            + " above=" + l.getBlockState(pos.above()));
      }
      int y = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, state);
      System.out.println(
          "PROBE real "
              + i
              + " "
              + pos
              + " "
              + real
              + " predicted "
              + col.getBlock(p.bed())
              + " top "
              + y
              + " opening "
              + l.getBlockState(pos.atY(p.archFloor())));
      if (i == 9) {
        check(col.getBlock(62).is(Blocks.WATER) && l.getBlockState(pos.atY(62)).is(Blocks.WATER),
            "blocked inlet");
      }
      // Compare the generator with its own phase. Decoration may replace exposed
      // rock. Check this seed's observed change separately from the base column.
      check(carved.getBlock() == col.getBlock(p.bed()).getBlock(), "carved material " + i);
      if (i == 12 && pos.equals(new BlockPos(-640, 95, 848))) {
        check(carved.is(Blocks.STONE) && real.is(Blocks.DIRT)
            && l.getBlockState(pos.above()).isAir(), "decorated stack cap");
      } else {
        check(!real.isAir() && real.getBlock() == col.getBlock(p.bed()).getBlock(),
            "real material " + i);
      }
      check(y == p.surface() + 1, "height " + i);
      if (i == 13)
        for (int a = 59; a <= 62; a++)
          check(
              l.getBlockState(pos.atY(a)).is(Blocks.WATER) && col.getBlock(a).is(Blocks.WATER),
              "arch channel " + a);
      if (i == 17 || i == 13)
        check(l.getBlockState(pos.atY(p.archFloor() + 1)).isAir(), "window " + i);
      if (i == 19) check(l.getBlockState(pos.above()).is(Blocks.LAVA), "lava stream");
      if (i == 21) check(l.getBlockState(pos.below()).is(Blocks.WATER), "lake ice");
      if (i == 23 || i == 24) check(l.getBlockState(pos.above()).is(Blocks.WATER), "meltwater");
      if (i == 2 || i == 7) {
        check(
            !l.getFluidState(pos.above()).isEmpty() || l.getBlockState(pos.above()).is(Blocks.ICE),
            "fluid " + i);
        for (int a = x - 48; a < x + 48; a++)
          for (int b = z - 48; b < z + 48; b++) {
            var s = model.profile(c, a, b);
            if (s.feature() != i) continue;
            for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
              var n = model.profile(c, a + dir.getStepX(), b + dir.getStepZ());
              check(n.surface() >= s.surface(), "leak " + a + "," + b + " " + s + " -> " + n);
            }
            wet++;
          }
      }
    }
    System.out.println("PROBE tested enclosed basin columns " + wet);
  }
}
