package descent;

import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

/** Quart coordinates throughout. All fields are world aligned and independent of chunk order. */
final class BiomeRegions {
  private static final ThreadLocal<BiomeRegions> LAST = new ThreadLocal<>();
  final long salt;
  private final ImprovedNoise east, south, relief;

  private BiomeRegions(long salt) {
    this.salt = salt;
    var rng = new XoroshiroRandomSource(salt ^ 0x41b59d24L);
    east = new ImprovedNoise(rng);
    south = new ImprovedNoise(rng);
    relief = new ImprovedNoise(rng);
  }

  static BiomeRegions at(long salt) {
    var last = LAST.get();
    if (last == null || last.salt != salt) {
      last = new BiomeRegions(salt);
      LAST.set(last);
    }
    return last;
  }

  // Each smoothstep has derivative at most 1.5. Even two quart steps
  // along all three axes change heat by at most 0.25. A neutral interval
  // of 0.40 therefore survives Minecraft's fuzzy cell selection.
  double heat(int x, int y, int z) {
    int k = Math.floorDiv(y, 48);
    double t = Relief.smooth(Math.floorMod(y, 48) / 48.);
    double a = Relief.noise(salt + 871L + k * 0x9E3779B97F4A7C15L, x, z, 96);
    double b = Relief.noise(salt + 871L + (k + 1) * 0x9E3779B97F4A7C15L, x, z, 96);
    return a + (b - a) * t;
  }

  static boolean accepts(float base, double heat) {
    return base < .15f ? heat <= -.20 : base >= 1.5f ? heat >= .20 : true;
  }

  // Translate the domain lattice, never the legal biome range.
  int shift(int x, int z) {
    return (int)
        Math.round(18 * relief.noise(x / 60., 0, z / 60.) + 5 * relief.noise(x / 21., 19, z / 21.));
  }

  long sample(int x, int y, int z, int shift) {
    // Distort broad domains with continuous fields, including at negative coordinates.
    double a = x / 43., b = y / 47., c = z / 43.;
    double u = (x + 20 * east.noise(a, b, c) + 4 * south.noise(3 * a, b, 3 * c)) / 76.;
    double w = (z + 20 * south.noise(a, b, c) + 4 * east.noise(3 * a, b, 3 * c)) / 76.;
    double v = (y + shift * .65) / 48.;
    int ix = (int) Math.floor(u), iy = (int) Math.floor(v), iz = (int) Math.floor(w);
    double best = Double.POSITIVE_INFINITY;
    long winner = 0;
    long key = salt ^ 0x65b94923L;
    for (int i = ix; i <= ix + 1; i++)
      for (int j = iy; j <= iy + 1; j++)
        for (int k = iz; k <= iz + 1; k++) {
          long h = Terrain.hash(key, i, j, k);
          // Limited jitter keeps the closest site among these eight corners.
          double dx = u - i + ((h & 1023) - 511.5) * .00019;
          double dy = v - j + (((h >>> 10) & 1023) - 511.5) * .00019;
          double dz = w - k + (((h >>> 20) & 1023) - 511.5) * .00019;
          double d = dx * dx + dy * dy + dz * dz;
          if (d < best) {
            best = d;
            winner = h;
          }
        }
    // Keep geometry and the weighted biome ticket independent.
    return Terrain.hash(winner, 53, 41, 29);
  }
}
