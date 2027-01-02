package testmod;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import terra.PreviewGrid;
import terra.Strata;

/** Exercise dry banks, water and mixed signs around chunk edges with a cold preview cache. */
public final class PreviewBankProbe {
  private PreviewBankProbe() {}

  public static void verify(ServerLevel level) {
    var src = level.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) src.getGenerator();
    var model = ((Strata) gen.getBiomeSource()).mountains;
    var state = src.randomState();
    // Find a low mountain fringe in each quadrant. Fixed points can land in open
    // ocean, where DH uses a different path and this check would cover nothing.
    var centers = new java.util.ArrayList<int[]>();
    for (int sx : new int[] {-1, 1})
      for (int sz : new int[] {-1, 1}) {
        search:
        for (int i = 1; i <= 96; i++)
          for (int k = 1; k <= 96; k++) {
            int x = sx * i * 64, z = sz * k * 64;
            int peak = model.surface(state.sampler(), x, z);
            if (peak >= 64 && peak <= 76) {
              centers.add(new int[] {x, z});
              break search;
            }
          }
      }
    if (centers.size() != 4) throw new AssertionError("No low fringe in every quadrant");
    int hits = 0, water = 0, banks = 0, errors = 0;
    for (int detail = 0; detail < 3; detail++) {
      int step = 2 << detail;
      for (var center : centers) {
        try (var grid = new PreviewGrid(gen, state, detail)) {
          for (int i = 0; i < 1024; i++) {
            int x = center[0] + ((i >> 5) - 16) * step;
            int z = center[1] + ((i & 31) - 16) * step;
            int peak = model.surface(state.sampler(), x, z);
            if (peak < 62 || peak >= 320) continue;
            int preview = PreviewGrid.surface(gen, state, level, model, x, z);
            int expected = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
            if (expected != preview && ++errors <= 5)
              System.out.println(
                  "PROBE mismatch " + x + " " + z + " " + expected + " vs " + preview);
            if (expected <= 65) water++;
            else if (expected <= 72) banks++;
            hits++;
          }
        }
      }
      System.out.println(
          "PROBE banks detail="
              + detail
              + " cumulative="
              + hits
              + " low="
              + water
              + " banks="
              + banks
              + " mismatches="
              + errors);
    }
    if (errors != 0 || banks == 0 || water == 0) throw new AssertionError("Preview parity or coverage");
  }
}
