package descent;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/** A bounded distance field in world coordinates. Never load neighboring chunks. */
final class Coastline {
  private static final ThreadLocal<Coastline> LOCAL = ThreadLocal.withInitial(Coastline::new);
  private WeakReference<Climate.Sampler> owner = new WeakReference<>(null);
  private final long[] keys = new long[128 * 128];
  private final byte[] wet = new byte[keys.length];
  private final float[] distances = new float[keys.length];

  private int cell(Climate.Sampler climate, int x, int z) {
    int i = (x & 127) | ((z & 127) << 7);
    long key = ((long) x << 32) | (z & 0xffffffffL);
    if (wet[i] == 0 || keys[i] != key) {
      // Surface ocean interval in the Overworld multi-noise map, excluding mushroom islands.
      double c =
          climate
              .continentalness()
              .compute(new DensityFunction.SinglePointContext(x * 32, 60, z * 32));
      wet[i] = (byte) (c < -.19 && c >= -1.05 ? 1 : -1);
      distances[i] = -1;
      keys[i] = key;
    }
    return i;
  }

  private float node(Climate.Sampler climate, int x, int z) {
    int i = cell(climate, x, z);
    if (wet[i] < 0) return 0;
    if (distances[i] >= 0) return distances[i];
    int best = 26 * 26;
    // Each ring covers four edges. No point on a more distant ring can
    // improve the Euclidean minimum once the ring radius exceeds it.
    for (int r = 1; r * r < best; r++) {
      for (int k = -r; k <= r; k++) {
        int d = r * r + k * k;
        if (d >= best) continue;
        if (wet[cell(climate, x + k, z + r)] < 0
            || wet[cell(climate, x + k, z - r)] < 0
            || wet[cell(climate, x + r, z + k)] < 0
            || wet[cell(climate, x - r, z + k)] < 0) best = d;
      }
    }
    return distances[i] = (float) (32 * Math.sqrt(best) - 16);
  }

  static double distance(Climate.Sampler climate, int x, int z) {
    var map = LOCAL.get();
    if (!map.owner.refersTo(climate)) {
      java.util.Arrays.fill(map.wet, (byte) 0);
      map.owner = new WeakReference<>(climate);
    }
    int u = x >> 5, v = z >> 5;
    double a = (x & 31) / 32., b = (z & 31) / 32.;
    return (map.node(climate, u, v) * (1 - a) + map.node(climate, u + 1, v) * a) * (1 - b)
        + (map.node(climate, u, v + 1) * (1 - a) + map.node(climate, u + 1, v + 1) * a) * b;
  }
}
