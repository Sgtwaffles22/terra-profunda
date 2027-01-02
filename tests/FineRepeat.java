package testmod;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import terra.PreviewGrid;
import terra.Strata;

/** Same 4,096 fine points each pass. Warm the JVM, but recreate the preview grid. */
public final class FineRepeat {
  public static void verify(ServerLevel level) {
    var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    var src = level.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) src.getGenerator();
    var model = ((Strata) gen.getBiomeSource()).mountains;
    var state = src.randomState();
    long[] costs = new long[5], bytes = new long[5];
    long reference = 0;
    for (int pass = -2; pass < 5; pass++) {
      long before = bean.getCurrentThreadAllocatedBytes();
      long start = bean.getCurrentThreadCpuTime();
      long hash = 1;
      try (var grid = new PreviewGrid(gen, state, 0)) {
        for (int i = 0; i < 4096; i++) {
          int x = 128 + 2 * (i >> 6), z = 704 + 2 * (i & 63);
          int h = model.surface(state.sampler(), x, z);
          if (h < 62 || h >= 320) throw new AssertionError("Wrong fine-grid fixture");
          hash = hash * 31 + PreviewGrid.surface(gen, state, level, model, x, z);
        }
      }
      if (pass >= 0) {
        costs[pass] = bean.getCurrentThreadCpuTime() - start;
        bytes[pass] = bean.getCurrentThreadAllocatedBytes() - before;
      }
      if (pass == -2) reference = hash;
      else if (reference != hash) throw new AssertionError("Fine-grid mismatch");
    }
    Arrays.sort(costs);
    Arrays.sort(bytes);
    System.out.printf("PROBE fine hash=%016x medianCpuMs=%.3f medianBytes=%d%n",
        reference, costs[2] / 1e6, bytes[2]);
  }
}
