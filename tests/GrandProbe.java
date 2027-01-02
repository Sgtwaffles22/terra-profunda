package testmod;

import java.io.*;
import java.nio.file.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import terra.*;

/** Audit the same locations with both ocean settings and all five styles. */
public final class GrandProbe {
  public static void verify(ServerLevel level) throws Exception {
    var src = level.getChunkSource();
    var state = src.randomState();
    var climate = state.sampler();
    var strata = (Strata) src.getGenerator().getBiomeSource();
    var current = strata.mountains;
    var options = strata.options.mountains().orElseThrow();
    if (current.generation != 15 || options.style() != MountainStyle.CLASSIC
        || !options.untamed().equals(Landforms.OFF)) throw new AssertionError("preset");
    System.out.println("PROBE seed=" + level.getSeed() + " oceans=" + strata.size() + " " + options);
    int[][] sites = {{2304,288,0},{2368,256,1},{-7840,4000,0},{-800,6976,0},
        {5472,2464,1},{4736,-8192,0},{-1600,-5248,1}};
    for (var style : MountainStyle.values()) {
      var model = new Ascension(options.withStyle(style), 15);
      for (int[] site : sites) {
        for (int k = -16; k <= 48; k++) {
          int x = site[0] + k * site[2], z = site[1] + k * (1 - site[2]);
          var p = model.profile(climate, x, z);
          if (p.feature() != 0 || p.meadow() || p.glacier() != 0)
            throw new AssertionError(style + " overlay at " + x + "," + z);
          if (style == MountainStyle.CLASSIC && (k == 0 || k == 32)) {
            int y = src.getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state) - 1;
            System.out.printf("PROBE spot %d %d baseY=%d%n", x, z, y);
          }
        }
      }
    }
    var gen = (net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator) src.getGenerator();
    int tx = strata.size() == 0 ? 432 : -1008, tz = strata.size() == 0 ? 640 : 672;
    var crossing = current.terrainProfile(gen, state, tx, tz);
    if (!crossing.riverTunnel()) throw new AssertionError("Missing crossing");
    var saved = new Ascension(options, 12);
    var off = new Ascension(new MountainOptions(500, 100, 100, 300, false, true,
        Landforms.OFF).withStyle(options.style()), 15);
    for (var m : new Ascension[] {saved, off}) {
      var slope = m.terrainProfile(gen, state, tx, tz);
      if (slope.riverTunnel() || !slope.equals(m.profile(climate, tx, tz)))
        throw new AssertionError("Crossing on disabled or saved profile");
    }
    int peak = 0, covered = 0;
    try (var out = new DataOutputStream(new BufferedOutputStream(
        Files.newOutputStream(Path.of(System.getenv("MAPDIR") + ".bin"))))) {
      for (int z = -8192; z <= 8192; z += 32) {
        for (int x = -8192; x <= 8192; x += 32) {
          var p = current.terrainProfile(gen, state, x, z);
          if (p.riverTunnel()) covered++;
          if (p.feature() != 0 || p.glacier() != 0 || p.meadow() || p.surface() > 500)
            throw new AssertionError("Unexpected profile at " + x + "," + z);
          peak = Math.max(peak, p.surface());
          out.writeShort(Math.max(63, p.surface()));
        }
      }
    }
    if (!current.terrainProfile(gen, state, tx, tz).equals(crossing))
      throw new AssertionError("Crossing changed on revisit");
    System.out.println("PROBE peak " + peak + " covered samples " + covered);
  }
}
