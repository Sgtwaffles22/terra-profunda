package testmod;

import java.nio.file.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.*;
import terra.*;

public class ColdGrid {
  public static void run(ServerLevel l) throws Exception {
    var bean =
        (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    if (!bean.isThreadAllocatedMemoryEnabled() || !bean.isThreadCpuTimeEnabled())
      throw new AssertionError("Run with thread allocation and CPU counters enabled");
    var src = l.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) src.getGenerator();
    var model = ((Strata) gen.getBiomeSource()).mountains;
    var state = src.randomState();
    var tag = System.getenv("COLD");
    boolean original = tag.startsWith("control");
    try (var data =
        new java.io.DataOutputStream(
            Files.newOutputStream(Path.of(System.getenv("RES"), tag + ".bin")))) {
      for (int d = 0; d <= 2; d++) {
        long bytes = bean.getCurrentThreadAllocatedBytes();
        long cpu = bean.getCurrentThreadCpuTime();
        long t = System.nanoTime();
        int n = 0, step = 2 << d;
        try (var g = original ? null : new PreviewGrid(gen, state, d)) {
          for (int i = 0; i < 4096; i++) {
            int x = 128 + (i >> 6) * step, z = 704 + d * 240 + (i & 63) * step;
            int h = model.surface(state.sampler(), x, z);
            if (h < 62 || h >= 320) continue;
            int y =
                original
                    ? gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, state)
                    : PreviewGrid.surface(gen, state, l, model, x, z);
            data.writeInt(y);
            n++;
          }
        }
        double ms = (System.nanoTime() - t) / 1e6;
        double cpuMs = (bean.getCurrentThreadCpuTime() - cpu) / 1e6;
        long allocated = bean.getCurrentThreadAllocatedBytes() - bytes;
        System.out.println(
            "PROBE cold "
                + d
                + " n="
                + n
                + " ms="
                + ms
                + " cpuMs="
                + cpuMs
                + " bytes="
                + allocated);
      }
      // Shift the leading edge by one chunk per batch. A new grid models each new pass.
      if (System.getenv("ROUTE") != null) {
        long[] times = new long[64];
        long bytes = bean.getCurrentThreadAllocatedBytes();
        long cpu = bean.getCurrentThreadCpuTime();
        int hits = 0;
        for (int batch = 0; batch < times.length; batch++) {
          long start = System.nanoTime();
          int detail = 1 + (batch / 32), step = 2 << detail;
          try (var grid = original ? null : new PreviewGrid(gen, state, detail)) {
            for (int dz = 0; dz < 16; dz += step)
              for (int dx = 0; dx < 64 * step; dx += step) {
                int x = 240 + dx, z = 848 + batch * 16 + dz;
                int h = model.surface(state.sampler(), x, z);
                if (h < 62 || h >= 320) continue;
                data.writeInt(original
                    ? gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, state)
                    : PreviewGrid.surface(gen, state, l, model, x, z));
                hits++;
              }
          }
          times[batch] = System.nanoTime() - start;
        }
        long allocated = bean.getCurrentThreadAllocatedBytes() - bytes;
        double cpuMs = (bean.getCurrentThreadCpuTime() - cpu) / 1e6;
        java.util.Arrays.sort(times);
        if (hits < 4000) throw new AssertionError("Short route");
        System.out.println("PROBE route n=" + hits
            + " ms=" + java.util.Arrays.stream(times).sum() / 1e6
            + " cpuMs=" + cpuMs + " bytes=" + allocated
            + " p50=" + times[31] / 1e6 + " p95=" + times[60] / 1e6
            + " max=" + times[63] / 1e6);
      }
    }
  }
}
