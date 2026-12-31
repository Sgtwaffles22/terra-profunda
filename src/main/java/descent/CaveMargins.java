package descent;

import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Locate mixed eight-block cubes before choosing wall and floor materials. Shared corners outside
 * the chunk come from the seeded source, never loaded neighbours.
 */
final class CaveMargins {
  // Four parallel edges per axis, ordered X, Z, Y. Each bit marks
  // different endpoint biomes. No biome holder survives construction.
  private final boolean blended;
  private final short[] edges = new short[242 * 4];

  CaveMargins(ChunkAccess chunk, Strata source, Climate.Sampler sampler, int bottom) {
    blended = source.blended;
    int x0 = chunk.getPos().x * 4, z0 = chunk.getPos().z * 4;
    Object[] low = new Object[9], high = new Object[9];
    for (int k = 0; k <= 242; k++) {
      int y = -500 + 2 * k;
      if (y * 4 < bottom) continue;
      for (int z = 0; z <= 4; z += 2)
        for (int x = 0; x <= 4; x += 2)
          high[(x + 3 * z) / 2] =
              x == 4 || z == 4
                  ? source.getNoiseBiome(x0 + x, y, z0 + z, sampler).value()
                  : chunk.getNoiseBiome(x0 + x, y, z0 + z).value();
      if (low[0] != null) {
        for (int i = 0; i < 4; i++) {
          int corner = i + (i >> 1);
          int mask = 0;
          for (int j = 0; j < 4; j++) {
            int q = corner + j + (j >> 1);
            if (low[q] != high[q]) mask |= 256 << j;
            Object[] layer = j < 2 ? low : high;
            int u = corner + (j & 1) * 3, v = corner + (j & 1);
            if (layer[u] != layer[u + 1]) mask |= 1 << j;
            if (layer[v] != layer[v + 3]) mask |= 16 << j;
          }
          edges[(k - 1) * 4 + i] = (short) mask;
        }
      }
      var swap = low;
      low = high;
      high = swap;
    }
  }

  // Interpolate the four parallel edges, tapering to zero at either end
  // along that axis. Opposite sides of a chunk face use identical edges.
  private static double weight(int bits, double a, double b, double along) {
    double lo = (bits & 1) * (1 - a) + ((bits >> 1) & 1) * a;
    double hi = ((bits >> 2) & 1) * (1 - a) + ((bits >> 3) & 1) * a;
    return (lo + (hi - lo) * b) * 4 * along * (1 - along);
  }

  boolean quiet(int x, int k, int z, double patch, boolean polished) {
    int mask = edges[(k >> 1) * 4 + (z >> 3) * 2 + (x >> 3)];
    if (mask == 0) return false;
    if (!polished) return patch > -.18;
    double u = ((x & 7) + .5) / 8, w = ((z & 7) + .5) / 8, v = (k & 1) * .5 + .25;
    if (blended) {
      // At multi-axis junctions combine the contributions instead of discarding
      // the second and third edges. Clamp patch noise to keep biome cores intact.
      double a = weight(mask, w, v, u), b = weight(mask >> 4, u, v, w);
      double c = weight(mask >> 8, u, w, v);
      double combined = 1 - (1 - a) * (1 - b) * (1 - c);
      return combined > .43 - .45 * Math.clamp(patch, -.65, .65);
    }
    double edge =
        Math.max(
            weight(mask, w, v, u),
            Math.max(weight(mask >> 4, u, v, w), weight(mask >> 8, u, w, v)));
    return edge > .48 - .62 * patch;
  }
}
