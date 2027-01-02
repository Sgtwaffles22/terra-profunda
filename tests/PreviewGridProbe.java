package testmod;

import terra.PreviewGrid;
import terra.Strata;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

/** Run in a fresh Ascension Large Oceans world, seed 8701097335672406833. */
public final class PreviewGridProbe {
  private PreviewGridProbe() {}

  public static void verify(ServerLevel level) {
    var source = level.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) source.getGenerator();
    var model = ((Strata) gen.getBiomeSource()).mountains;
    var state = source.randomState();
    // On this shallow shelf the truncated scan once returned Y65 instead of water.
    try (var grid = new PreviewGrid(gen, state, 2)) {
      int actual = PreviewGrid.surface(gen, state, level, model, 328, 1400);
      int expected = gen.getBaseHeight(328, 1400, Heightmap.Types.WORLD_SURFACE_WG, level, state);
      if (actual != 63 || expected != 63)
        throw new AssertionError("Shallow shelf expected 63, got " + expected + " and " + actual);
    }
    // A narrow or shifted query must not borrow a full-world result. Test the
    // same tile before, during and after a nested pass and include off-grid calls.
    var clipped = net.minecraft.world.level.LevelHeightAccessor.create(56, 16);
    int checked = 0;
    try (var outer = new PreviewGrid(gen, state, 0)) {
      for (int pass = 0; pass < 3; pass++) {
        try (var nested = pass == 1 ? new PreviewGrid(gen, state, 2) : null) {
          for (int x = 320; x < 336; x++)
            for (int z = 1392; z < 1408; z += 4) {
              for (var bounds : new net.minecraft.world.level.LevelHeightAccessor[]{level, clipped}) {
                int actual = PreviewGrid.surface(gen, state, bounds, model, x, z);
                int expected = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, bounds, state);
                if (actual != expected)
                  throw new AssertionError("Nested or clipped mismatch at " + x + " " + z
                      + " expected " + expected + " got " + actual);
                checked++;
              }
            }
        }
      }
    }
    System.out.println("PROBE nested and clipped checks=" + checked);
    // Chunk origins 512 blocks apart share a slot. Revisit the original tile
    // after replacement and exercise the reverse direction across zero.
    try (var grid = new PreviewGrid(gen, state, 1)) {
      for (int offset : new int[]{0, -512, 0, 512, 0}) {
        for (int dz = 0; dz < 16; dz += 4) {
          int x = 416 + offset, z = 928 + dz;
          int actual = PreviewGrid.surface(gen, state, level, model, x, z);
          int expected = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
          if (actual != expected) throw new AssertionError("Reused tile at " + x + " " + z);
        }
      }
    }
    int[][] origins = {{416, 928}, {432, 672}, {-512, -960}, {512, 1056}};
    for (int detail = 0; detail <= 2; detail++) {
      int step = 2 << detail, n = 0, water = 0, bad = 0;
      int[] expected = new int[1024];
      long reference = 0, candidate = 0;
      for (var site : origins) {
        long t = System.nanoTime();
        for (int i = 0; i < 1024; i++) {
          int x = site[0] + (i >> 5) * step, z = site[1] + (i & 31) * step;
          int peak = model.surface(state.sampler(), x, z);
          if (peak < 62 || peak >= 320) {
            expected[i] = Integer.MIN_VALUE;
            continue;
          }
          expected[i] = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
        }
        reference += System.nanoTime() - t;
        t = System.nanoTime();
        try (var grid = new PreviewGrid(gen, state, detail)) {
          for (int i = 1023; i >= 0; i--) {
            if (expected[i] == Integer.MIN_VALUE) continue;
            int x = site[0] + (i >> 5) * step, z = site[1] + (i & 31) * step;
            model.surface(state.sampler(), x, z);
            int y = PreviewGrid.surface(gen, state, level, model, x, z);
            if (y != expected[i] && ++bad <= 5)
              System.out.println("PROBE mismatch " + x + " " + z + " " + expected[i] + " vs " + y);
            if (y <= 64) water++;
            n++;
          }
        }
        candidate += System.nanoTime() - t;
      }
      System.out.println(
          "PROBE detail="
              + detail
              + " n="
              + n
              + " low="
              + water
              + " bad="
              + bad
              + " referenceMs="
              + reference / 1e6
              + " previewMs="
              + candidate / 1e6);
      if (bad != 0 || n < 256) throw new AssertionError("mismatch or inadequate coverage");
    }
  }
}
