package descent;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/** A bounded distance field in world coordinates. Never load neighboring chunks. */
final class Coastline {
  private static final ThreadLocal<Coastline> LOCAL = ThreadLocal.withInitial(() -> new Coastline(false));
  private static final ThreadLocal<Coastline> GUARDED = ThreadLocal.withInitial(() -> new Coastline(true));
  private final boolean guardIslands;

  private Coastline(boolean guardIslands) {
    this.guardIslands = guardIslands;
  }
  private WeakReference<Climate.Sampler> owner = new WeakReference<>(null);
  private final long[] keys = new long[128 * 128];
  private final byte[] wet = new byte[keys.length];
  private final byte[] openness = new byte[keys.length];
  private final float[] distances = new float[keys.length];

  // Adjacent chunks share a three-node halo. Keep only the last 64x64
  // lattice positions per worker and invalidate on sampler (world) changes.
  private final long[] bedKeys = new long[64 * 64];
  private final short[] beds = new short[bedKeys.length];

  private final long[] rockKeys = new long[4096];
  private final short[] rockHeights = new short[4096];
  private Geology geology;

  static int rock(Climate.Sampler climate, int x, int z, Geology g) {
    var map = forSampler(climate);
    if (g != map.geology) {
      map.geology = g;
      java.util.Arrays.fill(map.rockHeights, (short) 0);
    }
    int i = ((x >> 2) & 63) | (((z >> 2) & 63) << 6);
    long key = ((long) x << 32) | (z & 0xffffffffL);
    if (map.rockHeights[i] == 0 || map.rockKeys[i] != key) {
      map.rockHeights[i] =
          (short) (HadalOcean.computeFloor(climate, x, z, g) - HadalOcean.FLOOR + 1);
      map.rockKeys[i] = key;
    }
    return map.rockHeights[i] + HadalOcean.FLOOR - 1;
  }

  static int bed(Climate.Sampler climate, int x, int z) {
    var map = forSampler(climate);
    int i = ((x >> 2) & 63) | (((z >> 2) & 63) << 6);
    long key = ((long) x << 32) | (z & 0xffffffffL);
    if (map.beds[i] == 0 || map.bedKeys[i] != key) {
      // Zero means absent. All seabed heights are in [-1728, 63].
      map.beds[i] = (short) (HadalOcean.computeFloor(climate, x, z) - HadalOcean.FLOOR + 1);
      map.bedKeys[i] = key;
    }
    return map.beds[i] + HadalOcean.FLOOR - 1;
  }

  private int cell(Climate.Sampler climate, int x, int z) {
    int i = (x & 127) | ((z & 127) << 7);
    long key = ((long) x << 32) | (z & 0xffffffffL);
    if (wet[i] == 0 || keys[i] != key) {
      // Surface ocean interval in the Overworld multi-noise map, excluding mushroom islands.
      double c =
          climate
              .continentalness()
              .compute(new DensityFunction.SinglePointContext(x * 32, 60, z * 32));
      boolean sea = c < -.19 && c >= -1.05;
      // Dry slivers missed by the coarse distance field would stand on isolated pillars.
      // Check the surrounding cell on the biome lattice near either coastline threshold.
      // This is seed-based and shared across chunk edges, including the DH scratch pass.
      if (guardIslands && sea && (c > -.33 || c < -.91)) {
        outer:
        for (int dx = -16; dx < 16; dx += 4)
          for (int dz = -16; dz < 16; dz += 4) {
            double edge = climate.continentalness().compute(
                new DensityFunction.SinglePointContext(x * 32 + dx, 60, z * 32 + dz));
            if (edge >= -.19 || edge < -1.05) {
              sea = false;
              break outer;
            }
          }
      }
      wet[i] = (byte) (sea ? 1 : -1);
      distances[i] = -1;
      openness[i] = -1;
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

  // Sample the surrounding sea on two rings. A channel enclosed on both
  // sides gets a shorter shelf than a point facing open ocean. Interpolate
  // between world-space nodes so adjacent chunks agree at the seam.
  private int exposure(Climate.Sampler climate, int x, int z) {
    int i = cell(climate, x, z);
    if (openness[i] >= 0) return openness[i];
    int open = 0;
    for (int r = 8; r <= 12; r += 4) {
      int m = r * 3 / 4;
      for (int sign = -1; sign <= 1; sign += 2) {
        if (wet[cell(climate, x + sign * r, z)] > 0) open++;
        if (wet[cell(climate, x, z + sign * r)] > 0) open++;
        if (wet[cell(climate, x + sign * m, z + m)] > 0) open++;
        if (wet[cell(climate, x + sign * m, z - m)] > 0) open++;
      }
    }
    return openness[i] = (byte) open;
  }

  static double width(Climate.Sampler climate, int x, int z) {
    var map = forSampler(climate);
    int u = x >> 5, v = z >> 5;
    double a = (x & 31) / 32., b = (z & 31) / 32.;
    double n =
        (map.exposure(climate, u, v) * (1 - a) + map.exposure(climate, u + 1, v) * a) * (1 - b)
            + (map.exposure(climate, u, v + 1) * (1 - a) + map.exposure(climate, u + 1, v + 1) * a)
                * b;
    return Math.clamp((n - 7) / 7., 0, 1);
  }

  private static Coastline forSampler(Climate.Sampler climate) {
    return forSampler(climate, false);
  }

  private static Coastline forSampler(Climate.Sampler climate, boolean guarded) {
    var map = (guarded ? GUARDED : LOCAL).get();
    if (!map.owner.refersTo(climate)) {
      java.util.Arrays.fill(map.wet, (byte) 0);
      java.util.Arrays.fill(map.beds, (short) 0);
      map.geology = null;
      map.owner = new WeakReference<>(climate);
    }
    return map;
  }

  static double distance(Climate.Sampler climate, int x, int z) {
    return distance(climate, x, z, false);
  }

  static double distance(Climate.Sampler climate, int x, int z, boolean guarded) {
    var map = forSampler(climate, guarded);
    int u = x >> 5, v = z >> 5;
    double a = (x & 31) / 32., b = (z & 31) / 32.;
    return (map.node(climate, u, v) * (1 - a) + map.node(climate, u + 1, v) * a) * (1 - b)
        + (map.node(climate, u, v + 1) * (1 - a) + map.node(climate, u + 1, v + 1) * a) * b;
  }
}
