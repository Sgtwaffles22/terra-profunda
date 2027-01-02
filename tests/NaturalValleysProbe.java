package testmod;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import terra.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;

/** Run in a disposable seed 0 Ascension world with default settings. */
public final class NaturalValleysProbe {
  public static void verify(ServerLevel level) {
    var source = level.getChunkSource();
    var gen = source.getGenerator();
    var random = source.randomState();
    var climate = random.sampler();
    var model = ((Strata) gen.getBiomeSource()).mountains;
    var previous =
        MountainOptions.CODEC
            .parse(
                JsonOps.INSTANCE,
                JsonParser.parseString(
                    "{\"alpine\":true,\"living\":true,\"highlands\":true,\"erosion\":true,\"river_banks\":true}"))
            .getOrThrow();
    var old = new Ascension(previous);
    if (!model.naturalValleys
        || old.naturalValleys
        || !old.riverBanks
        || old.surface(climate, -5023, 558) != 500) throw new AssertionError("5.0.9 profile");
    int lower = 0, rock = 0, coast = 0, changed = 0, steepBefore = 0, steepAfter = 0;
    long[] hashes = new long[2];
    for (int pass = 0; pass < 2; pass++) {
      for (int i = 0; i < 65536; i++) {
        int n = pass == 0 ? i : 65535 - i;
        int x = -11000 + 11 * (n & 255), z = -500 + 10 * (n >> 8);
        var b = model.profile(climate, x, z);
        hashes[pass] += (n + 1L) * b.hashCode();
        if (pass != 0) continue;
        var a = old.profile(climate, x, z);
        int y = Math.max(b.bed(), 63), h = Math.max(a.bed(), 63);
        if (h != y) changed++;
        if (b.scree() && y < 150) rock++;
        if (h > 68 && y <= 68) lower++;
        if (h > y
            && climate
                    .continentalness()
                    .compute(
                        new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(
                            x, 64, z))
                < -.1) coast++;
        if (h > 63 && h < 230 && Math.abs(h - Math.max(63, old.surface(climate, x + 1, z))) >= 4)
          steepBefore++;
        if (y > 63 && y < 230 && Math.abs(y - Math.max(63, model.surface(climate, x + 1, z))) >= 4)
          steepAfter++;
      }
    }
    System.out.println(
        "PROBE valley lower="
            + lower
            + " rock="
            + rock
            + " coast="
            + coast
            + " changed="
            + changed
            + " large steps="
            + steepBefore
            + "/"
            + steepAfter
            + " hashes="
            + java.util.Arrays.toString(hashes));
    if (hashes[0] != hashes[1] || lower == 0 || rock == 0 || coast == 0)
      throw new AssertionError("valley survey");
    var types =
        new Heightmap.Types[] {Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG};
    int[][] original = new int[2][64];
    for (int pass = 0; pass < 4; pass++) {
      for (int i = 0; i < 64; i++) {
        int x = -9084 + (i & 7) * 5 + (pass == 2 ? 64 : 0), z = 5247 + (i >> 3) * 5;
        for (int h = 0; h < 2; h++) {
          int y = gen.getBaseHeight(x, z, types[h], level, random);
          if (pass == 0) original[h][i] = y;
          if ((pass == 1 || pass == 3) && y != original[h][i])
            throw new AssertionError("height cache collision");
        }
      }
    }
    System.out.println("PROBE height cache reuse and eviction passed");
  }
}
