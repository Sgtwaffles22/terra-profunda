package testmod;

import com.mojang.serialization.JsonOps;
import terra.*;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Run on a fresh default Ascension world, before placing features. */
public final class HighlandsProbe {
  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  public static void verify(ServerLevel level, int cx, int cz) {
    var source = level.getChunkSource();
    var climate = source.randomState().sampler();
    var strata = (Strata) source.getGenerator().getBiomeSource();
    var defaults = strata.options.mountains().orElseThrow();
    check(defaults.style() == MountainStyle.CLASSIC && strata.mountains.generation == 15, "defaults");
    var ops = JsonOps.INSTANCE;
    var json = MountainOptions.CODEC.encodeStart(ops, defaults).getOrThrow().getAsJsonObject();
    json.remove("style");
    check(MountainOptions.CODEC.parse(ops, json).getOrThrow().equals(defaults.withStyle(MountainStyle.ROLLING)), "missing style");
    json.addProperty("style", "invalid");
    check(MountainOptions.CODEC.parse(ops, json).error().isPresent(), "unknown style");
    var old = new Ascension(defaults, 9);
    var legacy = new Ascension(defaults.withStyle(MountainStyle.ALPINE), 9);
    int n = 192;
    int[] heights = new int[n * n];
    int[] previous = null;
    int highest = 0, summitX = cx, summitZ = cz;
    for (var style : MountainStyle.values()) {
      var options = defaults.withStyle(style);
      var encoded = MountainOptions.CODEC.encodeStart(ops, options).getOrThrow();
      check(MountainOptions.CODEC.parse(ops, encoded).getOrThrow().equals(options), "codec");
      var model = new Ascension(options, 15);
      int max = 0, cliffs = 0, pillars = 0, worst = 0;
      for (int k = 0; k < heights.length; k++) {
        int x = cx - n + (k % n) * 2, z = cz - n + (k / n) * 2;
        var p = model.profile(climate, x, z);
        check(p.feature() == 0 && p.glacier() == 0 && !p.meadow(), "later habitat");
        check(p.bed() <= p.surface() && p.surface() <= options.peak(), "height");
        heights[k] = Math.max(63, p.surface());
        max = Math.max(max, heights[k]);
        if (style == MountainStyle.CLASSIC && heights[k] > highest) {
          highest = heights[k];
          summitX = x;
          summitZ = z;
        }
        if ((k & 63) == 0)
          check(old.profile(climate, x, z).equals(legacy.profile(climate, x, z)), "legacy style");
      }
      check(!Arrays.equals(previous, heights), "no style change");
      previous = heights.clone();
      for (int k = heights.length - 1; k >= 0; k--) {
        int x = cx - n + (k % n) * 2, z = cz - n + (k / n) * 2;
        int h = heights[k];
        check(h == Math.max(63, model.surface(climate, x, z)), "cache traversal");
        if (k < n || k >= heights.length - n || k % n == 0 || k % n == n - 1) continue;
        int step = Math.max(Math.abs(h - heights[k + 1]), Math.abs(h - heights[k + n]));
        worst = Math.max(worst, step);
        if (step > 10) cliffs++;
        if (h - Math.max(Math.max(heights[k - 1], heights[k + 1]),
            Math.max(heights[k - n], heights[k + n])) > 6) pillars++;
      }
      System.out.printf("PROBE %d %s peak=%d maxStep=%d cliffs=%d pillars=%d%n",
          level.getSeed(), style, max, worst, cliffs, pillars);
      check(pillars == 0 && (style != MountainStyle.ROLLING || cliffs < 100), "slope outliers");
    }
    check(highest > 150, "select a mountain fixture");
    // Flood from the base and all lateral boundaries. Overhangs attached
    // through adjacent chunks are allowed, isolated interior blocks are not.
    var chunk = level.getChunk(summitX >> 4, summitZ >> 4, ChunkStatus.CARVERS, true);
    var pos = new BlockPos.MutableBlockPos();
    boolean[] rock = new boolean[(502 - 64) * 256];
    int[] queue = new int[rock.length];
    int count = 0, end = 0;
    for (int k = 0; k < rock.length; k++) {
      int x = k & 15, z = (k >> 4) & 15, y = 64 + (k >> 8);
      var block = chunk.getBlockState(pos.set((summitX & ~15) + x, y, (summitZ & ~15) + z));
      if (block.isAir() || !block.getFluidState().isEmpty()) continue;
      count++;
      if (x == 0 || x == 15 || z == 0 || z == 15 || y == 64) queue[end++] = k;
      else rock[k] = true;
    }
    int[] offsets = {-1, 1, -16, 16, -256, 256};
    for (int start = 0; start < end; start++) {
      for (int offset : offsets) {
        int nbor = queue[start] + offset;
        if (nbor >= 0 && nbor < rock.length && rock[nbor]) {
          rock[nbor] = false;
          queue[end++] = nbor;
        }
      }
    }
    System.out.printf("PROBE summit %d,%d solid=%d isolated=%d%n", summitX, summitZ, count, count-end);
    check(count > 0 && end == count, "floating terrain");
  }
}
