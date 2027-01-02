package terra;

import java.util.Arrays;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Seeded valley distance shared by terrain, structure queries and DH. This cache belongs to one
 * Ascension sampler on one worker. No chunk reads or retained noise generators.
 */
final class RiverBanks {
  private static final int STEP = 16, SIZE = 64;
  // Visit nodes in increasing squared distance. Stop at the first wet one.
  // One 64x64 window fits a complete 39x39 search and its adjacent queries.
  // Values are squared distance + 1. Zero is empty, DRY awaits a near survey
  // and FAR awaits the wider foothill survey. Neither sentinel means water.
  private static final int DRY = 1023, FAR = 1022;
  private static final int REACH = 20;
  private static final int[] OFFSETS = offsets(1, 6);
  private static final int[] OUTER = offsets(36, REACH);
  private static final float[] LENGTH = new float[REACH * REACH + 1];

  private static final int[] START = new int[LENGTH.length];

  static {
    // An adjacent completed query bounds the closest possible wet node here.
    // Skip only distances strictly below that bound, including rounding margin.
    for (int r = 36; r < START.length; r++) {
      double min = Math.sqrt(r) - 1;
      int k = 0;
      while (k < OUTER.length && (OUTER[k] >>> 16) < min * min - 1e-8) k++;
      START[r] = k;
    }
    for (int i = 0; i < LENGTH.length; i++) LENGTH[i] = (float) (STEP * Math.sqrt(i));
  }

  private static int[] offsets(int start, int radius) {
    int[] out = new int[4 * radius * radius];
    int n = 0;
    for (int r = start; r < radius * radius; r++)
      for (int dz = 1 - radius; dz < radius; dz++)
        for (int dx = 1 - radius; dx < radius; dx++)
          if (dx * dx + dz * dz == r) out[n++] = (r << 16) | ((dx & 255) << 8) | (dz & 255);
    return Arrays.copyOf(out, n);
  }

  private final long[] cells = new long[SIZE * SIZE];
  private final int limit;
  private final boolean lowland;
  private final double lowWater;
  private final boolean inland;

  RiverBanks(boolean valleys) {
    this(valleys, false);
  }

  RiverBanks(boolean valleys, boolean lowland) {
    this(valleys, lowland, .032);
  }

  RiverBanks(boolean valleys, boolean lowland, double lowWater) {
    this(valleys, lowland, lowWater, false);
  }

  private SurveyCache shared;

  static RiverBanks highlands(SurveyCache shared) {
    var survey = new RiverBanks(true, true, -.018, true);
    survey.shared = shared;
    return survey;
  }

  private RiverBanks(boolean valleys, boolean lowland, double lowWater, boolean inland) {
    this.inland = inland;
    this.lowWater = lowWater;
    this.lowland = lowland;
    limit = valleys ? 36 : 25;
  }

  private static int index(int i, int j) {
    return (i & 63) | ((j & 63) << 6);
  }

  private static long key(int i, int j) {
    // The slot holds both low six bits. Store both remaining 26-bit tags
    // alongside the ten-bit state, including across negative coordinates.
    return ((long) (i >> 6) << 36) | (((j >> 6) & 0x3ffffffL) << 10);
  }

  // Use the valley and sea-level depth fields together. Weirdness alone also
  // describes dry inland valleys, and a biome label alone misses wet edges.
  // Reserve the coastal shelf and shallow tributaries too. Scan the four
  // quadrants of each 16-block node so that a narrow bend can fall between
  // node centres without leaving a tall finger of land. Never query biomes
  // here: the surface biome itself depends on the resulting height.
  private boolean nearWater(Climate.Sampler sampler, int x, int z) {
    for (int dx = -4; dx <= 4; dx += 8)
      for (int dz = -4; dz <= 4; dz += 8) {
        var p = new DensityFunction.SinglePointContext(x + dx, 63, z + dz);
        if (sampler.continentalness().compute(p) < -.165) return true;
        double depth = sampler.depth().compute(p);
        if (depth < lowWater || (depth < .02 && Math.abs(sampler.weirdness().compute(p)) < .067))
          return true;
      }
    return false;
  }

  private boolean channel(Climate.Sampler sampler, int i, int j) {
    int slot = index(i, j);
    long k = key(i, j);
    if (cells[slot] == 0 || (cells[slot] & ~1023L) != k) {
      if (shared != null) {
        int index = (i & 127) | ((j & 127) << 7);
        long saved = shared.shore.get(index);
        // The key and state are published together. Only the wet/dry decision
        // is shared, never a partial distance or a worker's search frontier.
        if (saved == 0 || (saved & ~1023L) != k) {
          saved = k | (nearWater(sampler, i * STEP, j * STEP) ? 1 : DRY);
          shared.shore.set(index, saved);
        } else ServerWork.mark(7);
        cells[slot] = saved;
        return (saved & 1023) == 1;
      }
      var ctx = new DensityFunction.SinglePointContext(i * STEP, 63, j * STEP);
      boolean channel =
          inland ? nearWater(sampler, i * STEP, j * STEP) :
          lowland
              ? sampler.depth().compute(ctx) < lowWater
              : Math.abs(sampler.weirdness().compute(ctx)) <= .067
                  && sampler.depth().compute(ctx) < -.018;
      cells[slot] = k | (channel ? 1 : DRY);
    }
    return (cells[slot] & 1023) == 1;
  }

  private int state(int i, int j) {
    long value = cells[index(i, j)];
    return (value & ~1023L) == key(i, j) ? (int) (value & 1023) : 0;
  }

  private double node(Climate.Sampler sampler, int i, int j) {
    int slot = index(i, j);
    if (channel(sampler, i, j)) return 0;
    int state = (int) (cells[slot] & 1023);
    if (state != DRY) return LENGTH[Math.min(limit, state - 1)];
    for (int offset : OFFSETS) {
      int r = offset >>> 16;
      if (r >= limit) break;
      if (channel(sampler, i + (byte) (offset >> 8), j + (byte) offset)) {
        cells[slot] = key(i, j) | (r + 1);
        return LENGTH[r];
      }
    }
    cells[slot] = key(i, j) | FAR;
    return LENGTH[limit];
  }

  private int firstOffset(int i, int j) {
    int r = state(i, j) - 1;
    return r >= 36 && r < START.length ? START[r] : 0;
  }

  private double hillside(Climate.Sampler sampler, int i, int j) {
    int value = state(i, j);
    if (value == 0 || value == DRY) {
      double near = node(sampler, i, j);
      if (near < 96) return near;
    } else if (value != FAR) return LENGTH[value - 1];
    int start = Math.max(firstOffset(i - 1, j), firstOffset(i, j - 1));
    if (start == 0) start = Math.max(firstOffset(i + 1, j), firstOffset(i, j + 1));
    int nearest = REACH * REACH;
    for (int n = start; n < OUTER.length; n++) {
      int offset = OUTER[n];
      if (channel(sampler, i + (byte) (offset >> 8), j + (byte) offset)) {
        nearest = offset >>> 16;
        break;
      }
    }
    cells[index(i, j)] = key(i, j) | (nearest + 1);
    return LENGTH[nearest];
  }

  // Shallow tributaries and flooded hollows can fall between the main river
  // nodes. Treat their lowlands as a separate foothill survey, never as a new
  // waterway. Away from confirmed water leave a low, undulating bench.
  double rollingDistance(Climate.Sampler sampler, int x, int z, double distance, long seed) {
    if (distance <= 14) return distance;
    double d = rounded(sampler, x, z, true);
    double bench = 27 + 6 * Relief.noise(seed + 831, x, z, 92);
    return 1.2 * d + bench * Relief.smooth((distance - 14) / 48.);
  }

  // Use the same continuous distance for the apron and the high country.
  // The first 24 blocks stay open, then the grade builds gradually. The
  // smooth minimum preserves lower undulations and the original inland crest.
  static double inlandRise(double rise, double distance) {
    if (rise <= 63) return rise;
    double run = Math.max(0, distance - 24);
    double ceiling = 63 + 2.50 * run * run / (run + 64);
    double width = Math.min(56, .55 * (Math.min(rise, ceiling) - 63));
    if (width <= 0) return 63;
    double blend = Math.max(0, width - Math.abs(ceiling - rise));
    return Math.min(rise, ceiling) - blend * blend / (4 * width);
  }

  static double rolling(double rise, double d) {
    if (rise <= 63) return rise;
    double run = Math.max(0, d - 18);
    double ceiling = 63 + 2.05 * run * run / (run + 36);
    // Smooth minimum with a vanishing blend at the toe, so low banks never sink.
    double width = Math.min(110, .55 * (Math.min(rise, ceiling) - 63));
    if (width <= 0) return 63;
    double blend = Math.max(0, width - Math.abs(ceiling - rise));
    return Math.min(rise, ceiling) - blend * blend / (4 * width);
  }

  // In open valleys leave a broad bench. In occasional rocky narrows the
  // shoulder rises sooner, but still gives the native channel room.
  static double valley(double rise, double distance, long seed, int x, int z) {
    if (distance >= 96) return rise;
    double bend = Relief.noise(seed + 831, x, z, 172);
    double gorge = Relief.smooth((bend - .36) / .36);
    double floor = 21 - 9 * gorge + 3 * Relief.noise(seed + 832, x, z, 68);
    double t = Math.max(0, (distance - floor) / (96 - floor));
    double limit = 63 + t * (15 + t * (139 + 340 * t + gorge * 260 * (1 - t)));
    // Ease back into the high ridge without narrowing the lower valley.
    limit += 70 * Relief.smooth((t - .70) / .25);
    double blend = Math.max(0, 18 - Math.abs(limit - rise));
    return Math.min(rise, limit) - blend * blend / 72;
  }

  // A narrow spur between two bends can otherwise inherit a pointed grid
  // corner. Round only the low shoulder with a quadratic B-spline, always
  // deferring to the original survey where the channel needs more room.
  double shoulder(Climate.Sampler sampler, int x, int z, double distance) {
    if (distance <= 12 || distance >= 64) return distance;
    double rounded = rounded(sampler, x, z, false);
    return distance - Math.max(0, distance - rounded) * Relief.smooth((64 - distance) / 15.);
  }

  double valleyWidth(Climate.Sampler sampler, int x, int z) {
    return rounded(sampler, x, z, true);
  }

  // Reuse the horizontal pass of the quadratic filter on adjacent rows.
  // Worker and sampler lifetime match the node cache. Include both survey modes in the key.
  private final long[] rowKeys = new long[256];
  private final double[] rowValues = new double[256];

  private double rounded(Climate.Sampler sampler, int x, int z, boolean wide) {
    int i = (x + 8) >> 4, j = (z + 8) >> 4;
    double u = (x - i * 16) / 16., v = (z - j * 16) / 16.;
    double left = .5 * (.5 - u) * (.5 - u), right = left + u;
    double up = .5 * (.5 - v) * (.5 - v), down = up + v;
    double rounded = 0;
    for (int k = -1; k <= 1; k++) {
      int zNode = j + k;
      int slot = (x & 31) | ((zNode & 7) << 5);
      long key = ((long) x << 32) | ((zNode & 0x3fffffffL) << 2) | (wide ? 2 : 1);
      if (rowKeys[slot] != key) {
        double a = wide ? hillside(sampler, i - 1, zNode) : node(sampler, i - 1, zNode);
        double b = wide ? hillside(sampler, i, zNode) : node(sampler, i, zNode);
        double c = wide ? hillside(sampler, i + 1, zNode) : node(sampler, i + 1, zNode);
        rowValues[slot] = left * a + (1 - left - right) * b + right * c;
        rowKeys[slot] = key;
      }
      double row = rowValues[slot];
      rounded += row * (k < 0 ? up : k > 0 ? down : 1 - up - down);
    }
    return rounded;
  }

  double distance(Climate.Sampler sampler, int x, int z) {
    int i = x >> 4, j = z >> 4;
    double fx = (x & 15) / 16., fz = (z & 15) / 16.;
    double a = node(sampler, i, j);
    if (fx != 0) a += fx * (node(sampler, i + 1, j) - a);
    if (fz == 0) return a;
    double b = node(sampler, i, j + 1);
    if (fx != 0) b += fx * (node(sampler, i + 1, j + 1) - b);
    return a + fz * (b - a);
  }

  static double taper(double rise, double distance) {
    // Reserve a flat floodplain, then a shallow toe and a progressively steeper shoulder.
    double t = Math.max(0, distance - 14);
    double limit = 63 + t * (.32 + t * (.049 + .00085 * t));
    double blend = Math.max(0, 12 - Math.abs(limit - rise));
    return Math.min(rise, limit) - blend * blend / 48;
  }
}
