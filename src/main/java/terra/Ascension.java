package terra;

import static terra.Relief.noise;
import static terra.Relief.smooth;
import static net.minecraft.world.level.block.Blocks.*;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * A seeded upper surface shared by terrain, structure queries and distant previews. All coordinates
 * are absolute. A dry column can only raise the native surface.
 */
public final class Ascension {
  public static final int PEAK = 500, CEILING = 768;
  private static final int ORIGINAL_PEAK = 1536;
  public static final Ascension LEGACY = new Ascension(false), COMPACT = new Ascension(true);
  public final int ceiling;
  final boolean compact;
  public final int peak;
  final MountainOptions settings;
  public final int generation;
  private Geology geology = Geology.DEFAULT;

  Ascension(MountainOptions m, int generation, Geology g) {
    this(m, generation);
    geology = g;
  }

  private final int span;
  private final double rough;
  private final boolean caves, rolling, weathered, grand, classic, carved;
  private final boolean originalBands;
  // A missing style on a legacy world must never opt that world into new terrain.
  private final MountainStyle style;
  final boolean alpine, living, highlands, erosion;
  public final boolean riverBanks, naturalValleys;
  private static final Profile NONE = new Profile(0, 0, 0, 0, 0, false, 0);

  public record Profile(
      int bed,
      int surface,
      int trees,
      int snow,
      int ice,
      boolean bank,
      int falling,
      boolean meadow,
      int glacier,
      int archFloor,
      int archRoof,
      boolean scree,
      int feature) {
    public Profile(
        int bed,
        int surface,
        int trees,
        int snow,
        int ice,
        boolean bank,
        int falling,
        boolean meadow,
        int glacier,
        int archFloor,
        int archRoof,
        boolean scree) {
      this(
          bed, surface, trees, snow, ice, bank, falling, meadow, glacier, archFloor, archRoof,
          scree, 0);
    }

    public boolean outlet() {
      return feature == UntamedEarth.OUTLET;
    }

    public boolean island() {
      return feature == UntamedEarth.ISLAND;
    }

    public boolean inlet() {
      return feature == UntamedEarth.INLET;
    }

    boolean coastalArch() {
      return (feature == UntamedEarth.BRIDGE || feature == UntamedEarth.GROTTO)
          && archRoof > archFloor;
    }

    public Profile(int bed, int surface, int trees, int snow, int ice, boolean bank, int falling) {
      this(bed, surface, trees, snow, ice, bank, falling, false, 0, 0, 0, false);
    }

    public boolean riverTunnel() {
      return archFloor == 63 && archRoof >= 68 && feature == 0;
    }

    boolean window(int y) {
      return y >= archFloor && y < archRoof;
    }

    Profile shaped(int y, int from, int to) {
      return new Profile(y, y, trees, snow, ice, false, 0, meadow, glacier, from, to, scree);
    }

    boolean wet() {
      return surface > bed;
    }
  }

  private Ascension(boolean compact) {
    this(compact, null);
  }

  public Ascension(MountainOptions settings) {
    this(true, java.util.Objects.requireNonNull(settings));
  }

  public Ascension(MountainOptions settings, int generation) {
    this(true, java.util.Objects.requireNonNull(settings), generation);
  }

  private Ascension(boolean compact, MountainOptions settings) {
    this(compact, settings, 0);
  }

  private Ascension(boolean compact, MountainOptions settings, int generation) {
    this.generation = generation;
    // The save decides the rules. A previously saved style or a zero feature
    // slider alone must never change the ecology of an existing mountain.
    originalBands = generation >= 12;
    this.settings = settings;
    alpine = settings != null && settings.alpine();
    living = alpine && settings.living();
    highlands = living && settings.highlands();
    erosion = highlands && settings.erosion();
    weathered = generation >= 11 && erosion;
    riverBanks = erosion && settings.riverBanks();
    naturalValleys = riverBanks && settings.naturalValleys();
    this.compact = compact;
    peak = settings == null ? (compact ? PEAK : ORIGINAL_PEAK) : settings.peak();
    // Range count is proportional to the inverse square of cell spacing.
    span =
        settings == null
            ? 5120
            : 2 * (int) Math.round(2560 * Math.sqrt(100. / settings.frequency()));
    rough = settings == null ? 0 : settings.ruggedness() / 100.;
    rolling = generation >= 9 && settings != null;
    style = generation >= 10 && settings != null ? settings.style() : null;
    // Grand uses the 5.0.2 divide and summit math inside the modern water and support rules.
    grand = style == MountainStyle.GRAND;
    classic = style == MountainStyle.CLASSIC;
    carved = settings != null && (!rolling || grand);
    caves = settings == null || settings.caves();
    ceiling = compact ? CEILING : 2032;
  }

  // Cached by identity, since two presets may use different continentalness with the same seed.
  // Keep no reference to a NoiseChunk between tasks.
  private static final class Cache {
    final WeakReference<Climate.Sampler> owner;
    final long seed;
    RiverBanks rivers, foothills;
    private ImprovedNoise perlin;

    // One seeded gradient field per sampler and worker. Offset slices keep the
    // three wavelengths independent without advancing a shared random stream.
    double swells(int x, int z) {
      if (perlin == null) perlin = new ImprovedNoise(new LegacyRandomSource(seed ^ 0x6A71235D4L));
      double bend = perlin.noise(x / 530., 0, z / 530.);
      double a = x + 56 * bend, b = z - 38 * bend;
      return 138 * perlin.noise(a / 340., 23, b / 340.)
          + 40 * perlin.noise(a / 152., 47, b / 152.)
          + 9 * perlin.noise(a / 78., 83, b / 78.);
    }
    UntamedEarth earth;
    final long[] keys = new long[4096], columns = new long[4096];
    final double[] values = new double[4096];
    final long[] finished = new long[4096];
    final double[] zWeights = new double[4];
    final Profile[] natural = new Profile[4096];
    final int[] us = new int[128];
    final long[] ridges = new long[128];
    final Spine[] spines = new Spine[128];
    final long[] surveys = new long[64];
    final byte[] crossing = new byte[64];
    final Profile[] profiles = new Profile[4096];
    final it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap streams =
        new it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap(16);

    final SurveyCache shared;
    Cache(Climate.Sampler sampler, SurveyCache shared) {
      this.shared = shared;
      owner = new WeakReference<>(sampler);
      seed = Strata.climateSalt(sampler) ^ 0x78a18f425c791243L;
      Arrays.fill(keys, Long.MIN_VALUE);
    }

    double inland(Climate.Sampler climate, int i, int k) {
      int index = (i * 397 + k * 89) & 4095;
      long key = BlockPos.asLong(i, 0, k);
      if (keys[index] != key) {
        double c =
            climate
                .continentalness()
                .compute(new DensityFunction.SinglePointContext(i * 96, 64, k * 96));
        values[index] = smooth((c + .14) / .28);
        keys[index] = key;
      }
      return values[index];
    }

    // Soften the entire transition inland. No discontinuous biome masks on a peak.
    double land(Climate.Sampler sampler, int x, int z) {
      int i = Math.floorDiv(x, 96), k = Math.floorDiv(z, 96);
      double a = Math.floorMod(x, 96) / 96., b = Math.floorMod(z, 96) / 96.;
      double sum = 0;
      // Keep the original accumulation order for archived worlds.
      for (int v = -1; v <= 2; v++) zWeights[v + 1] = weight(b - v);
      for (int u = -1; u <= 2; u++) {
        double wx = weight(a - u);
        for (int v = -1; v <= 2; v++) sum += wx * zWeights[v + 1] * inland(sampler, i + u, k + v);
      }
      return smooth((sum - .34) / .62);
    }

    private static double weight(double distance) {
      double d = Math.abs(distance), t = 2 - d;
      return d < 1 ? (4 - 6 * d * d + 3 * d * d * d) / 6 : t * t * t / 6;
    }
  }

  private final ThreadLocal<Cache> local = new ThreadLocal<>();

  private volatile SurveyCache shared;

  // Only share the primary seeded sampler. Transient noise samplers stay local.
  private SurveyCache surveys(Climate.Sampler sampler) {
    if (generation < 15 || !DeepSections.ENABLED) return null;
    var grid = shared;
    if (grid == null || grid.expired()) {
      synchronized (this) {
        if (shared == null || shared.expired()) shared = new SurveyCache(sampler);
        grid = shared;
      }
    }
    return grid.matches(sampler) ? grid : null;
  }

  private Cache cache(Climate.Sampler sampler) {
    Cache c = local.get();
    if (c == null || !c.owner.refersTo(sampler)) local.set(c = new Cache(sampler, surveys(sampler)));
    return c;
  }

  long volcano(Climate.Sampler sampler, int x, int z) {
    if (originalBands || !naturalValleys || settings.untamed().volcanoes() == 0) return Long.MIN_VALUE;
    Cache c = cache(sampler);
    if (c.earth == null) c.earth = new UntamedEarth(settings, c.seed, generation, geology);
    if (c.rivers == null) c.rivers = new RiverBanks(true);
    return c.earth.volcano(sampler, c.rivers, x, z);
  }

  public int surface(Climate.Sampler sampler, int x, int z) {
    return profile(sampler, x, z).surface;
  }

  private static int index(int x, int z) {
    return (x & 63) | ((z & 63) << 6);
  }

  private Profile raw(Cache c, Climate.Sampler sampler, int x, int z) {
    int i = index(x, z);
    long key = BlockPos.asLong(x, 0, z);
    if (c.columns[i] != key || c.natural[i] == null) {
      c.natural[i] = compute(c, sampler, x, z, false);
      c.columns[i] = key;
    }
    return c.natural[i];
  }

  // Any cached face that already proves support avoids a second surface query.
  // A miss follows the exact original survey, including every limiting neighbor.
  private static boolean supported(Cache c, int x, int z, int lowerBound, int radius) {
    for (int d = 0; d < 4; d++) {
      int nx = x + (d == 0 ? -radius : d == 1 ? radius : 0),
          nz = z + (d == 2 ? -radius : d == 3 ? radius : 0);
      int i = index(nx, nz);
      if (c.natural[i] != null
          && c.columns[i] == BlockPos.asLong(nx, 0, nz)
          && c.natural[i].bed >= lowerBound) return true;
    }
    return false;
  }

  public Profile profile(Climate.Sampler sampler, int x, int z) {
    Cache c = cache(sampler);
    int i = index(x, z);
    long key = BlockPos.asLong(x, 0, z);
    if (c.finished[i] == key && c.profiles[i] != null) return c.profiles[i];
    boolean publish = c.shared != null && ((x | z) & 3) == 0;
    if (publish) {
      Profile hit = c.shared.get(x, z);
      if (hit != null) {
        ServerWork.mark(6);
        c.finished[i] = key;
        return c.profiles[i] = hit;
      }
    }
    if (!originalBands && naturalValleys && !settings.untamed().equals(Landforms.OFF)) {
      if (c.earth == null) c.earth = new UntamedEarth(settings, c.seed, generation, geology);
      if (c.rivers == null) c.rivers = new RiverBanks(true);
      Profile core = c.earth.core(sampler, c.rivers, x, z);
      if (core != null) {
        c.finished[i] = key;
        return c.profiles[i] = core;
      }
    }
    var p = raw(c, sampler, x, z);
    // A solitary spire cannot stand more than three blocks above every face neighbor.
    // Short-circuit on the uphill side. Exclude water, banks and the original models.
    if (alpine && p.bed > 80 && !p.bank && !p.wet() && !supported(c, x, z, p.bed - 3, 1)) {
      int support = raw(c, sampler, x - 1, z).bed;
      if (p.bed > support + 3) support = Math.max(support, raw(c, sampler, x + 1, z).bed);
      if (p.bed > support + 3) support = Math.max(support, raw(c, sampler, x, z - 1).bed);
      if (p.bed > support + 3) support = Math.max(support, raw(c, sampler, x, z + 1).bed);
      if (p.bed > support + 3) {
        int y = Math.max(63, support) + 3;
        p = p.shaped(y, 0, 0);
      }
    }
    // Test the width of a dry spur across chunk edges. A backed cliff
    // or long ridge has an uphill neighbor at this radius. Preserve the
    // channel banks, ice and potential bridge decks.
    if (naturalValleys
        && p.bed > 84
        && !p.bank
        && !p.wet()
        && p.glacier == 0
        && !supported(c, x, z, p.bed - 10, 3)) {
      int support = raw(c, sampler, x - 3, z).bed;
      if (support < p.bed - 10) support = Math.max(support, raw(c, sampler, x + 3, z).bed);
      if (support < p.bed - 10) support = Math.max(support, raw(c, sampler, x, z - 3).bed);
      if (support < p.bed - 10) support = Math.max(support, raw(c, sampler, x, z + 3).bed);
      if (support < p.bed - 10) p = p.shaped(Math.max(63, support) + 10, 0, 0);
    }
    if (generation >= 6
        && p.bed > 92
        && !p.bank
        && !p.wet()
        && p.glacier == 0
        && !supported(c, x, z, p.bed - 15, 5)) {
      int foothold = raw(c, sampler, x - 5, z).bed;
      if (foothold < p.bed - 17) foothold = Math.max(foothold, raw(c, sampler, x + 5, z).bed);
      if (foothold < p.bed - 17) foothold = Math.max(foothold, raw(c, sampler, x, z - 5).bed);
      if (foothold < p.bed - 17) foothold = Math.max(foothold, raw(c, sampler, x, z + 5).bed);
      if (p.bed > foothold + 17) p = p.shaped(Math.max(64, foothold) + 17, 0, 0);
    }
    if (generation >= 7
        && erosion
        && p.bed > 110
        && !p.wet()
        && !p.bank
        && p.glacier == 0
        && geology.get(Geology.Field.INTENSITY) > 0) {
      // A broad shoulder must continue at least one way. Ease isolated walls
      // into their highest backing slope without cutting connected ridges.
      if (!supported(c, x, z, p.bed - 29, 9)) {
        int back = 0;
        for (int k = 0; k < 4 && back < p.bed - 29; k++) {
          int dx = k == 0 ? 9 : k == 1 ? -9 : 0, dz = k == 2 ? 9 : k == 3 ? -9 : 0;
          back = Math.max(back, raw(c, sampler, x + dx, z + dz).bed);
        }
        if (back > 63 && back < p.bed - 29) p = p.shaped(back + 29, 0, 0);
      }
    }
    if (living && caves && p.bed > 190 && !p.bank && !p.wet() && p.glacier == 0)
      p = arch(c, sampler, x, z, p);
    if (!originalBands && generation >= 6
        && p.bed > 133
        && !p.wet()
        && !p.bank
        && p.glacier == 0
        && p.archRoof == 0
        && LivingPlanet.district(c.seed, x, z, geology) > .26
        && noise(c.seed + 454, x, z, 488) > .19
        && p.bed < p.snow
        && (!rolling || (p.bed < 196 && p.snow > settings.snow() + 8))) {
      p =
          new Profile(
              p.bed,
              p.bed,
              p.trees,
              p.snow,
              p.ice,
              false,
              0,
              false,
              0,
              0,
              0,
              true,
              UntamedEarth.MESA);
    }
    if (c.earth != null) p = c.earth.apply(sampler, c.rivers, x, z, p);
    if (generation >= 1
        && c.earth != null
        && settings.untamed().habitats() > 0
        && p.bed > 118
        && p.bed < p.snow
        && !p.bank
        && !p.wet()
        && p.glacier == 0
        && p.archRoof == 0
        && (p.feature == 0 || p.feature >= 14 && p.feature <= 16)) {
      int slope = 0;
      for (int dir = 0; dir < 4 && slope < 7; dir++) {
        int ax = x + (dir == 0 ? 2 : dir == 1 ? -2 : 0),
            az = z + (dir == 2 ? 2 : dir == 3 ? -2 : 0);
        slope = Math.max(slope, raw(c, sampler, ax, az).bed - p.bed);
      }
      int threshold = style == null || style == MountainStyle.ALPINE ? 2 : 3;
      if (slope >= 5 || slope >= threshold && noise(c.seed + 372, x, z, 19) > .31) {
        double boulder = noise(c.seed + 34, x, z, 4);
        int y =
            Math.min(
                peak,
                p.bed + (slope < 6 ? (int) Math.round(3 * smooth((boulder - .28) / .37)) : 0));
        if (generation >= 7 && geology.get(Geology.Field.INTENSITY) > 0) {
          double fan = smooth((noise(c.seed + 9092, x, z, 23) + .26) / .68);
          double block = smooth((boulder - .11) / .56);
          if (weathered) {
            // Prefer the foot of the face. Leave uninterrupted rock on steep slopes.
            fan *= smooth((9 - slope) / 5.) * smooth((boulder + .24) / .56);
          }
          y = Math.min(peak, p.bed + (int) Math.round(fan * (1 + block * (style == null ? 3 : 1 + 2 * style.relief))));
        }
        p =
            new Profile(
                y, y, p.trees, p.snow, p.ice, false, 0, false, 0, 0, 0, true, UntamedEarth.TALUS);
      }
    }
    if (generation >= 7
        && caves
        && erosion
        && p.bed > 201
        && !p.bank
        && !p.wet()
        && p.glacier == 0
        && p.archRoof == 0
        && p.feature == 0
        && rough > 0
        && geology.get(Geology.Field.INTENSITY) > 0) {
      // Short dry recesses on exposed faces only. A solid uphill column
      // behind the cut carries the roof. Never hollow a lone spike.
      double shelf = noise(c.seed + 9094, x, z, 21);
      if (shelf > .38) {
        for (int k = 0; k < 4; k++) {
          int dx = k == 0 ? 1 : k == 1 ? -1 : 0, dz = k == 2 ? 1 : k == 3 ? -1 : 0;
          Profile outside = raw(c, sampler, x + dx, z + dz);
          if (outside.bed < 80 || outside.bed > p.bed - 10 || outside.bank || outside.wet())
            continue;
          Profile support = raw(c, sampler, x - dx, z - dz);
          if (support.bed < p.bed || support.bank || support.wet() || support.glacier > 0) continue;
          int high = p.bed - 6;
          p = p.shaped(p.bed, high - 2 - (int) (shelf * 3), high);
          break;
        }
      }
    }
    if (publish) c.shared.put(x, z, p);
    c.finished[i] = key;
    return c.profiles[i] = p;
  }

  // Test the entire deck against the uncut ridge, including both shoulders.
  // Cache negative surveys too. This never depends on an adjacent chunk being present.
  private boolean crossing(
      Cache c,
      Climate.Sampler sampler,
      long key,
      int cx,
      int cz,
      boolean east,
      int radius,
      int roof) {
    int slot = (int) (key >>> 22) & 63;
    if (c.crossing[slot] != 0 && c.surveys[slot] == key) return c.crossing[slot] > 0;
    c.surveys[slot] = key;
    c.crossing[slot] = -1;
    for (int across = -radius; across <= radius; across++) {
      for (int length = -5; length <= 5; length++) {
        Profile p = raw(c, sampler, cx + (east ? length : across), cz + (east ? across : length));
        if (p.bed < roof + 6 || p.bank || p.wet() || p.glacier != 0) return false;
      }
    }
    c.crossing[slot] = 1;
    return true;
  }

  // Survey a cross-section of a spur at fixed world coordinates. Both ends
  // can break out into air. A single open side creates a sheltered overhang.
  private Profile arch(Cache c, Climate.Sampler sampler, int x, int z, Profile p) {
    int i = Math.floorDiv(x, 96), k = Math.floorDiv(z, 96);
    long key = Terrain.hash(c.seed, i, 181, k);
    if ((key & 3) == 0) return p;
    int cx = i * 96 + 44 + (int) (key >>> 4 & 7), cz = k * 96 + 44 + (int) (key >>> 7 & 7);
    boolean east = (key & 4) == 0;
    int along = east ? x - cx : z - cz, side = east ? z - cz : x - cx;
    int radius = 7 + (int) (key >>> 10 & 7);
    if (Math.abs(side) >= radius || Math.abs(along) > 39) return p;
    Profile center = raw(c, sampler, cx, cz);
    if (center.bank || center.wet() || center.glacier > 0 || center.bed < 221) return p;
    int a = raw(c, sampler, cx - (east ? 39 : 0), cz - (east ? 0 : 39)).bed;
    int b = raw(c, sampler, cx + (east ? 39 : 0), cz + (east ? 0 : 39)).bed;
    int floor = center.bed - 22 - (int) (key >>> 14 & 7);
    if (Math.min(a, b) >= floor - 2 || p.bed < floor) return p;
    if (highlands
        && center.bed < peak - 48
        && (key & 1) != 0
        && Math.abs(along) <= 21
        && crossing(c, sampler, key, cx, cz, east, radius, floor + radius + 4)) {
      // Keep a broad root on each bank. The irregular rim slopes back into
      // the ridge so a closed shoulder does not end in a rectangular shaft.
      double rim = noise(key + 811, x, z, 8);
      int span = Math.clamp((int) Math.round(4 + 1.8 * noise(key + 812, side, 0, 8)), 3, 5);
      if (Math.abs(along) > span) {
        double width = radius * (.73 + .18 * rim);
        double across = smooth((width + 3 - Math.abs(side)) / 5.);
        double down = smooth((21. - Math.abs(along)) / 9.);
        double channel = across * down;
        int bottom = floor - 1 - (int) (2 + 2 * rim);
        int bed = p.bed - (int) Math.round(channel * (p.bed - bottom));
        return p.shaped(Math.min(bed, p.bed), 0, 0);
      }
      int ceiling =
          floor + (int) ((radius + 4) * Math.sqrt(1. - (double) side * side / (radius * radius)));
      return p.shaped(p.bed, floor, ceiling);
    }
    // Grade the ends of a recess into the hillside. Vary its sill inside
    // the aperture, keeping both banks and the deck thickness unchanged.
    if (erosion) {
      double shoulder = Math.abs((double) side / radius);
      double retreat = smooth((Math.abs(along) - 16.) / 23.);
      int lift =
          (int)
              Math.round(
                  (2.5 * shoulder * shoulder + 3 * retreat)
                      * (.85 + .32 * noise(key + 813, x, z, 13)));
      floor += lift;
      if (p.bed < floor) return p;
    }
    // Taper the recess into the rock on a closed end.
    int inset = Math.max(0, (along < 0 ? a : b) > floor ? Math.abs(along) - 18 : 0);
    double r = 1. - (double) side * side / (radius * radius) - inset * inset / 441.;
    if (r <= 0) return p;
    int roof = floor + (int) ((radius + 4) * Math.sqrt(r));
    if (roof <= floor) return p;
    if (p.bed < roof + 5) {
      if (!erosion) return p.shaped(floor - 1, 0, 0);
      // Erode only the center of a weak opening. Blend the sides into
      // solid rock so a whole rectangular slice cannot fall out at once.
      double depth = smooth(r / .56) * smooth((roof + 5 - p.bed) / 6.);
      // Shallow recesses taper into the shoulder. Keep the arch itself
      // wherever the roof has enough rock above it.
      if (style != null) depth *= .28 + .72 * style.relief;
      int lip = p.bed - (int) Math.round((p.bed - floor + 1) * depth);
      return p.shaped(lip, 0, 0);
    }
    // The arch must run into at least one solid shoulder at roof height.
    for (int dir = -1; dir <= 1; dir += 2) {
      for (int offset = side + dir; Math.abs(offset) <= radius; offset += dir) {
        Profile abutment = raw(c, sampler, east ? x : cx + offset, east ? cz + offset : z);
        if (abutment.bed < roof + (erosion ? 8 : 5) || abutment.bank || abutment.wet()) break;
        if (Math.abs(offset) == radius) return p.shaped(p.bed, floor, roof);
      }
    }
    return p;
  }

  private record Spine(double axis, double crest, double pass, double shift, double spur) {}

  // Reuse along-range noise across the width of a slope. Verify both hash and coordinate.
  private Spine spine(Cache c, long h, int u) {
    int slot = u & 127;
    if (c.spines[slot] != null && c.ridges[slot] == h && c.us[slot] == u) return c.spines[slot];
    double axis = 280 * noise(h + 13, u, 0, 760) + 76 * noise(h + 14, u, 0, 240);
    if (carved)
      axis += rough * (19 * noise(h + 33, u, 0, 87) + 5 * noise(h + 34, u, 0, 24));
    double crest = .74 + .21 * noise(h + 2, u, 0, 490) + .13 * noise(h + 3, u, 0, 160);
    double shift = alpine && !rolling ? 116 * noise(h + 104, u, 0, 290) + 32 * noise(h + 105, u, 0, 87) : 0;
    double pass = !carved ? 0 : 1 - smooth(Math.abs(noise(h + 93, u, 0, 408)) / .24);
    c.us[slot] = u;
    c.ridges[slot] = h;
    return c.spines[slot] =
        new Spine(
            axis,
            crest,
            pass,
            shift,
            highlands && !rolling ? 570 * noise(h + 121, u, 0, 640) + 130 * noise(h + 122, u, 0, 195) : 0);
  }

  // Survey the same seed and style before the valley mask lowers the ridge.
  int ridge(Climate.Sampler sampler, int x, int z) {
    return compute(cache(sampler), sampler, x, z, true).bed;
  }

  private Profile compute(Cache c, Climate.Sampler sampler, int x, int z, boolean survey) {
    long seed = c.seed;
    int ox = (int) (seed & 4095), oz = (int) ((seed >>> 12) & 4095);
    int tx = Math.floorDiv(x + ox, span), tz = Math.floorDiv(z + oz, span);
    long h = Terrain.hash(seed, tx, 981, tz);
    int cx = tx * span + span / 2 - ox, cz = tz * span + span / 2 - oz;
    boolean swap = (h & 1) != 0;
    int u = swap ? z - cz : x - cx, v = swap ? x - cx : z - cz;
    int edgeX = Math.min(2432, span / 2 - 64), edgeZ = Math.min(2192, span / 2 - 64);
    if (Math.abs(u) >= edgeX || Math.abs(v) >= edgeZ) return NONE;
    Spine spine = spine(c, h, u);
    double axis = spine.axis;
    double d = Math.abs(v - axis);
    double taper = smooth((edgeX - Math.abs(u)) / 920.) * smooth((1750 - d) / 1510.);
    if (settings != null) taper *= smooth((edgeZ - Math.abs(v)) / 304.);
    if (taper < .003) return NONE;
    double land = c.land(sampler, x, z);
    if (land <= 0) return NONE;
    var climatePoint = new DensityFunction.SinglePointContext(x, 64, z);
    if (compact) {
      // The 96-block smoothing grid can bridge narrow inlets, particularly with Large Oceans.
      // Fade the uplift out at the local ocean boundary before shaping any inland waterways.
      double coast =
          sampler.continentalness().compute(climatePoint);
      // Dissipate uplift before it reaches the narrow coastal shelf.
      if (classic) {
        // A single long fade avoids stacking two local masks on the same slope.
        land *= smooth((coast + .167) / .24);
      } else land *= smooth((coast + .19) / (erosion ? .15 : .12));
      if (!classic && naturalValleys && coast < -.035) {
        // Leave beaches to native surface rules and widen the apron inland.
        land *= smooth((coast + .167) / .132);
      }
      if (settings != null && land <= 0) return NONE;
    }
    double fold = Math.abs(noise(h + 22, x, z, 360) + .21 * noise(h + 23, x, z, 115));
    // Ease through the divide instead of mirroring two steep slopes at one block.
    boolean rounded = style != null && !grand && !classic;
    double radius = rounded ? 62 - 54 * style.relief : 0;
    if (rounded) {
      d = Math.sqrt(d * d + radius * radius) - radius;
      fold = Math.sqrt(fold * fold + .0064) - .08;
    }
    double ridge = Math.max(0, 1 - d / 610.);
    double crest = spine.crest;
    double power = .68 + (h >>> 41 & 1023) * .00040;
    double rock =
        noise(h + 8, x, z, 64) * 23 + noise(h + 9, x, z, 23) * 7 + noise(h + 10, x, z, 8) * 2;
    if (classic) rock = .40 * rock + rough * c.swells(x, z);
    if (rounded) rock *= .52 + .64 * style.relief;
    double rise =
        58
            + land
                * taper
                * (power
                        * (610
                            + 940 * ridge * crest
                            + 355 * noise(h + 5, x, z, 610)
                            - 430 * fold
                            + 98 * noise(h + 6, x, z, 155))
                    + rock);
    double cliff = 1;
    if (rolling && !grand && !classic) {
      // Start with the original Ascension fold. Broad swells change the skyline
      // without stacking sharp cuts, scarps and teeth on the same slope.
      double swell = 24 * noise(h + 94, x, z, 138) + 9 * noise(h + 95, x, z, 54);
      if (style != null) {
        // Break the skyline only in occasional upland outcrops. The same
        // broad base keeps the more rugged styles out of the river corridor.
        double upland = smooth((rise - 420) / 700.);
        swell *= .68 + .5 * style.relief;
        if (upland > 0 && style != MountainStyle.ROLLING) {
          double crag = noise(h + 97, x, z, 108);
          double face = smooth((crag - .13) / .32);
          swell += style.relief * upland *
              (135 * crag + 93 * face + 42 * noise(h + 98, x, z, 37));
        }
      }
      rise += land * taper * rough * swell;
    } else if (carved) {
      // Drainage lines widen downhill. A second, longer wavelength cuts passes
      // through the divide, with small broken rock faces confined to the heights.
      double upland = smooth((rise - 180) / 820.);
      double drainage = Math.abs(noise(h + 91, x, z, 208) + .25 * noise(h + 92, x, z, 64));
      double pass = spine.pass;
      if (alpine && !grand) {
        // Winding saddles follow the divide rather than slicing it in straight lines.
        double trail = u + spine.shift + 95 * noise(h + 106, v, 0, 196);
        double phase = trail / 835. + (h & 63) / 64.;
        double width = .14 + .07 * (1 - upland);
        pass = .45 * pass + .74 * (1 - smooth(Math.abs(phase - Math.rint(phase)) / width));
      }
      double valley = 1 - smooth(drainage / ((alpine && !grand ? .19 : .11) + .16 * (1 - upland)));
      double crags =
          54 * noise(h + 94, x, z, 47) + 22 * noise(h + 95, x, z, 16) + 7 * noise(h + 96, x, z, 6);
      if (erosion && !grand) crags *= .55 + .45 * smooth((rise - 280) / 600.);
      rise +=
          land
              * taper
              * (rough * (.2 + .8 * upland) * crags
                  - (0.55 + .45 * rough) * upland * (valley * 175 + pass * ridge * 235));
      if (alpine && !grand) {
        // An asymmetric rock scarp with a broad talus apron below the break.
        cliff = noise(h + 107, x, z, 125) + .16 * noise(h + 108, x, z, 31);
        // Widen the talus transition near the valley floor. Retain exposed
        // faces and the existing ridge envelope on the high divide.
        double width = erosion ? .105 + .15 * (1 - smooth((rise - 370) / 570.)) : .105;
        double face = smooth((cliff - .08) / width) - smooth((cliff + .56) / 1.05);
        rise += land * taper * upland * (rough * (124 * face + .49 * crags) - 62 * valley);
      }
      // Smooth the foot of a range into the existing lowlands.
      if (rise < 245) rise = 58 + (rise - 58) * (.52 + .48 * smooth((rise - 58) / 187));
    }
    if (highlands && !rolling && rise > 64) {
      // A winding subsidiary divide intersects the main ridge at irregular intervals.
      double shoulder = 1 - smooth(Math.abs(v - axis - spine.spur) / 295.);
      if (shoulder > 0)
        rise +=
            land
                * taper
                * smooth((rise - 64) / 196.)
                * shoulder
                * (125 + rough * 88 * noise(h + 123, x, z, 189));
    }
    // The upper envelope follows the winding divide. A fixed height clamp turns
    // every tall ridge into a plateau. Let the flanks and saddles descend from
    // isolated high points, then blend into the ordinary rock below the crest.
    // Start below the lowest possible cap and its 48-block blend, even at 200% ruggedness.
    if (rise > (carved ? 1040 : 1200)) {
      int spacing = 232 + (int) ((h >>> 16) & 127);
      double saddle = Math.abs(Math.floorMod(u, spacing) - spacing / 2);
      if (rounded) saddle = Math.sqrt(saddle * saddle + radius * radius) - radius;
      double slope = (1.12 * d + .79 * saddle) * (1 + .18 * noise(h + 77, x, z, 67));
      if (carved) {
        // Warp both ridge faces and the crest. Vary the saddle positions without
        // discontinuities at the repeating cell edges.
        double shift = rough * (24 * noise(h + 84, x, z, 75) + 6 * noise(h + 85, x, z, 23));
        double phase = (u + shift) / spacing;
        double crestDist = Math.abs(phase - Math.floor(phase) - .5) * spacing;
        double flank =
            Math.abs(
                v - axis - rough * (8 * noise(h + 86, x, z, 38) + 3 * noise(h + 87, x, z, 11)));
        double facets = .94 + .29 * noise(h + 78, x, z, 45) + .18 * noise(h + 79, x, z, 17);
        if (alpine && !grand) {
          double tooth =
              Math.abs(noise(h + 109, x, z, 21)) + .36 * Math.abs(noise(h + 110, x, z, 8));
          facets += (.10 + .46 * tooth) * smooth((flank + crestDist) / 36);
        }
        slope = (1.12 * flank + .8 * crestDist) * (.76 + rough * facets);
      }
      double relief =
          !carved
              ? 285
              : 285 + rough * (48 * noise(h + 87, x, z, 89) + 24 * noise(h + 88, x, z, 37));
      double cap = ORIGINAL_PEAK + .99 - relief * Math.tanh(slope / relief);
      double blend = Math.max(0, 48 - Math.abs(rise - cap));
      rise = Math.min(rise, cap) - blend * blend / 192;
    }
    // Rescale the completed ridge around sea level, preserving coasts and summit shapes.
    if (compact) rise = 63 + (rise - 63) * ((peak + .99 - 63) / (ORIGINAL_PEAK + .99 - 63));
    // Ease the lower slope into a rolling valley bench, with no abrupt
    // change at the native coastline or at the start of the high crags.
    if (generation >= 6 && !rolling) rise = LivingPlanet.divide(seed, x, z, rise, peak, geology);
    if (generation >= 7 && erosion && !rolling)
      rise = SculptedEarth.ridge(seed, x, z, u, v - axis, rise, peak, rough, geology);
    if (rounded && rise > 63 && rise < 210) {
      double foothill = smooth((rise - 63) / 46.) * smooth((210 - rise) / 87.);
      rise += foothill * (13 * noise(seed + 836, x, z, 134) + 4 * noise(seed + 837, x, z, 56));
    }
    if (weathered && rise > 68) {
      double erosivePower = Math.min(1.35, rough * (.72 + .42 * style.relief)
          * geology.scale(Geology.Field.INTENSITY));
      rise = HighlandErosion.shape(h, u, v, v - axis, rise, peak, classic ? .12 * erosivePower : grand ? .22 * erosivePower : erosivePower);
    }
    if (survey) {
      int y = Math.min(peak, (int) rise);
      return new Profile(y, y, 0, 0, 0, false, 0);
    }
    double glade = 0;
    if (!originalBands && living && rise > 76 && rise < 264) {
      double foot = smooth((rise - 76) / 80.) * (1 - smooth((rise - 156) / 76.));
      rise -= (rolling ? 2 : 8) * foot;
      glade =
          smooth((rise - 132) / 33.)
              * (1 - smooth((rise - 202) / 62.))
              * smooth((noise(seed + 617, x, z, 212) + .18) / .65);
      rise += (174 + 11 * noise(seed + 618, x, z, 122) - rise) * (rolling ? .18 : .67) * glade;
    }
    double riverDistance = Double.POSITIVE_INFINITY;
    // Skip the survey below the native surface, except where a hanging
    // basin can lift this column back up to its own water level.
    int a = Math.abs(v), side = Integer.signum(v), center = u < 0 ? -710 : 710;
    int outlet = alpine ? 1460 : 1070;
    boolean catchment = a >= 200 && a <= outlet + 170 && Math.abs(u - center) < 252;
    if ((generation >= 15 || riverBanks) && rise < 63 && !catchment) return NONE;
    if (generation >= 15) {
      if (c.foothills == null) c.foothills = RiverBanks.highlands(c.shared);
      riverDistance = c.foothills.valleyWidth(sampler, x, z);
      rise = RiverBanks.inlandRise(rise, riverDistance);
    } else if (riverBanks) {
      if (c.rivers == null) c.rivers = new RiverBanks(naturalValleys);
      riverDistance = c.rivers.distance(sampler, x, z);
      if (rolling && naturalValleys) {
        // Grand uses the river depth threshold for the outer survey too. A dry
        // lowland alone should not cut an entire pass through the old divide.
        if (c.foothills == null) c.foothills = new RiverBanks(true, true, grand || classic ? -.018 : .032);
        riverDistance = c.foothills.rollingDistance(sampler, x, z, riverDistance, seed);
        // Vary the run of the shoulder independently of the physical distance
        // used to protect waterways. This also keeps lake placement seed-stable.
        double run = riverDistance;
        if (rounded && run > 18)
          run = 18 + (run - 18) * (.84 + .40 * style.relief + .045 * noise(seed + 838, x, z, 172));
        if (weathered && !grand && !classic && run > 18)
          run -= Math.min(120, run - 18) * (.028 + .038 * noise(seed + 839, x, z, 178));
        // Keep the floodplain clear. Using the rounded distance directly avoids
        // multiplying the steepest part of the bench by the bank gradient.
        if (classic && run > 14) {
          // Spread the climb over the surveyed valley instead of compressing it.
          run = 1.13 * c.foothills.valleyWidth(sampler, x, z);
        } else if (grand && run > 14) {
          double distance = c.foothills.valleyWidth(sampler, x, z);
          run = 18 + 1.82 * Math.max(0, distance - 18);
        }
        rise = RiverBanks.rolling(rise, run);
      } else if (naturalValleys) {
        double shoulder = c.rivers.shoulder(sampler, x, z, riverDistance);
        rise = RiverBanks.valley(rise, shoulder, seed, x, z);
        if (generation >= 7 && geology.get(Geology.Field.INTENSITY) > 0)
          rise = SculptedEarth.valley(seed, x, z, rise, shoulder);
        // Eroded shelves follow the local outcrop rather than a global Y band.
        double footing =
            smooth((rise - 76) / 52.)
                * (1 - smooth((rise - 260) / 110.))
                * smooth((peak - rise) / 32.);
        if (footing > 0) {
          double seam = noise(seed + 833, x, z, 56) + .23 * noise(seed + 834, x, z, 15);
          rise +=
              footing
                  * rough
                  * (4.5 * (smooth((seam + .086) / .172) - .5) + 1.65 * noise(seed + 835, x, z, 9));
        }

      } else rise = RiverBanks.taper(rise, riverDistance);
    }
    int water = 0, falling = 0;
    boolean cirque = false;
    boolean protectBank = false;
    // Each catchment has one surveyed course. Its lake and outlet use the same
    // grade on both sides of chunk boundaries. Skip the entire course near ocean.
    if (catchment) {
      double offset = u - center - bend(h, center, v);
      double lateral = Math.abs(offset);
      if (lateral < 180 && channel(c, sampler, cx, cz, swap, center, side, h)) {
        double dist =
            Math.min(
                Math.hypot(lateral, (a - 452) * .70) - 53,
                Math.min(
                    Math.hypot(lateral, a - outlet) - 32,
                    Math.hypot(lateral, Math.max(0, Math.max(452 - a, a - outlet))) - 5));
        if (highlands && a < 577) {
          double bowl = Math.hypot(lateral * .87, (a - 440) * .68);
          double rim = style == null ? 62 : 67 - 4 * style.relief;
          if (weathered) rim += 6 * noise(h + 4810, x, z, 57);
          dist = Math.min(dist, bowl - rim);
          cirque = bowl < rim + 5;
        }
        if (naturalValleys) {
          // Let the channel flare into a plunge pool below each ledge and
          // blend into the lower tarn. Both columns of a lip have equal width.
          int run = (a == 649 || a == 902) ? a - 1 : a;
          double downstream = smooth((run - 535) / 840.);
          double pool = 0;
          if (settings.waterfalls()) {
            int delta = Math.min(Math.abs(run - 661), Math.abs(run - 914));
            pool = style == null ? 5 * smooth(1 - delta / 15.) : 7 * smooth(1 - delta / 19.);
          }
          double width = 5 + 2.75 * downstream + pool + 5 * smooth((run - 1360) / 85.);
          if (style != null) width += 1.5 + noise(h + 48, center, run, 82);
          if (generation >= 2) dist = FrontierWaterways.delta(h, run, offset, dist);
          double residual = Math.max(0, Math.max(452 - a, a - outlet));
          dist = Math.min(dist, Math.hypot(lateral, residual) - width);
          if (weathered && run > 669 && run < 896) {
            double tributary = HighlandErosion.feeder(h, run - 728, offset, 112, 33);
            // Keep the new banks continuous at the limits of the branch.
            double fade = smooth((run - 669) / 48.) * smooth((896 - run) / 48.);
            dist += (Math.min(dist, tributary) - dist) * fade;
          }
        }
        // Turn the alpine shore inland before it can cross a lowland river.
        // Keep a dry rim instead of slicing straight through a lake or its outlet.
        if (generation >= 15 || (rolling && naturalValleys)) {
          // Do not lift the low river when grading the edge of a hanging basin.
          dist = Math.max(dist, 128 - riverDistance);
        } else if (riverBanks) dist = Math.max(dist, (62 - riverDistance) * 2.5);
        protectBank = dist < 12;
        double blend = 1 - smooth((dist - 5) / 105.);
        double bank = Math.clamp(dist * .54, -17, 38);
        if (weathered && settings.waterfalls() && dist < 0) {
          int below = Math.min(Math.abs(a - 661), Math.abs(a - 914));
          bank -= 4 * smooth(1 - below / 12.) * smooth(-dist / 6.);
        }
        if (style != null && dist > 0) {
          // A shallow inner shelf around lakes and a dry apron for sheltered meadows.
          bank *= .52 + .48 * smooth(dist / 48);
          if (a < 570 && dist > 12 && dist < 46) glade = Math.max(glade, smooth((46 - dist) / 22));
        }
        if (generation >= 7 && dist > 0 && geology.get(Geology.Field.INTENSITY) > 0) {
          // A V-shaped inner gorge broadens into the original lake rim.
          double flow = smooth((a - 516) / 82.) * smooth((1010 - a) / 88.);
          bank +=
              flow
                  * (style == null ? 1 : .28 + .72 * style.relief)
                  * smooth(dist / 14)
                  * smooth((68 - dist) / 33)
                  * (13 + 5 * noise(h + 9090, x, z, 29));
        }
        // Let the lip turn back into the slope. Only the gorge itself should have a sheer drop.
        double edge = smooth((dist - 2) / 33.);
        int upperDrop = compact ? 10 : 30, lowerDrop = compact ? 14 : 44;
        int totalDrop = compact ? 93 : 312;
        int lake = compact ? 288 : 734;
        if (settings != null) {
          double scale = (peak - 63) / 437.;
          lake = 63 + (int) Math.round(225 * scale);
          totalDrop = (int) Math.round(93 * scale);
          upperDrop = (int) Math.round(10 * scale);
          lowerDrop = (int) Math.round(14 * scale);
          if (highlands) {
            // Raise only the hanging basin and its lip. Keep the lower outlet fixed.
            int step = (int) Math.round(26 * scale);
            lake += step;
            upperDrop += step;
          }
          if (!settings.waterfalls()) {
            totalDrop += upperDrop + lowerDrop;
            upperDrop = lowerDrop = 0;
          }
          bank = Math.max(bank, -Math.min(14, 7 + scale * 7));
        }
        bank +=
            edge
                * (upperDrop * ((a >= 649 ? 1 : 0) - smooth((a - 613) / 72.))
                    + lowerDrop * ((a >= 902 ? 1 : 0) - smooth((a - 859) / 86.)));
        int grade =
            lake
                - (generation >= 8
                    ? RiverCourse.alpineDrop(h, a, totalDrop)
                    : Math.clamp(a - 535, 0, 493) * totalDrop / 493)
                - (a >= 649 ? upperDrop : 0)
                - (a >= 902 ? lowerDrop : 0);
        if (alpine && a > 1028) {
          // Continue the same water level past the old outlet, easing into a low tarn.
          double tDown = Math.min(1, (a - 1028) / 372.);
          grade -= (int) Math.round(64 * ((peak - 63) / 437.) * tDown * (1.22 - .22 * tDown));
        }
        // At a spillway the seeded bend is identical on both sides. Keep the
        // bank high at the lip and join the pool with flowing water, never a
        // free-standing column of source blocks.
        if (settings != null && settings.waterfalls()) {
          int lip = a < 902 ? 649 : 902, drop = a < 902 ? upperDrop : lowerDrop;
          if (a >= lip && a < lip + 20) {
            if (dist >= 0) bank += drop * (1 - edge) * (1 - smooth((a - lip) / 20.));
            else if (a == lip) {
              int slopeStep =
                  generation >= 8 ? 0 : (a - 535) * totalDrop / 493 - (a - 536) * totalDrop / 493;
              falling = drop + slopeStep - 1;
            }
          }
        }
        rise += (grade + bank - rise) * blend;
        if (dist < 0) {
          water = grade + falling;
          // A full lip keeps the upstream lake attached at the step.
          if (settings != null) rise = Math.min(rise, grade - 1);
        }
      }
    }
    if (rise < 63) return NONE;
    double t = noise(seed + 81, x, z, 450) + .24 * noise(seed + 82, x, z, 59);
    if (!originalBands && generation >= 6 && rise > 93) {
      t = .46 * t + .69 * sampler.temperature().compute(climatePoint)
          - .18 * sampler.humidity().compute(climatePoint);
    }
    int bed = Math.min(peak, (int) Math.floor(rise));
    // A gallery breaking through a slope exposes its floor. Include that cut
    // in the height and material seen by every consumer, including DH.
    if (caves && !rolling && bed >= (compact ? 224 : 320) && !protectBank) {
      int g = gallery(seed, x, z, bed / 96);
      int from = g >> 8, end = from + (g & 255);
      if (end > from && bed >= from && bed < end + 3) bed = from - 1;
    }
    if (originalBands) {
      // Original Ascension climate bands, rescaled vertically as in 5.0.1.
      int snow = (int) (settings.snow() + 46 * t);
      return new Profile(bed, Math.max(water, bed), Math.min(snow - 47, (int) (213 + 28 * t)),
          snow, (int) (settings.snow() + 80 + 43 * t), protectBank, falling);
    }
    if (settings != null) {
      double exposure = noise(seed + 83, x, z, 87) + .28 * noise(seed + 84, x, z, 18);
      int snow = (int) Math.round(settings.snow() + 31 * t + 12 * exposure);
      if (alpine) {
        // Sheltered gullies carry snow lower. Exposed crags break up the snow margin.
        snow += (int) Math.round(13 * noise(seed + 85, x, z, 32) + 6 * noise(seed + 86, x, z, 13));
      }
      int trees = Math.min(snow - 47, (int) Math.round(213 + 28 * t + 9 * exposure));
      int glacier = 0;
      boolean meadow = living && glade > .36 && !protectBank && bed >= 148 && bed < snow - 34;
      if (living && falling > 0 && water >= snow - 48 && Math.abs(v) == 649) {
        // Freeze the lip as a solid cascade down to the pool. Keep each
        // column's full support and report its new top to both heightmaps.
        glacier = water - bed + 1;
        bed = water;
        falling = 0;
      } else if (living && !protectBank && water == 0 && bed > snow + 23 && bed > 246) {
        double tongue = noise(seed + 72, x, z, 145) + .32 * noise(seed + 73, x, z, 41);
        if (tongue > .20 && bed >= snow + 66 - 36 * tongue) {
          double line = Math.abs(noise(seed + 640, x, z, 45) + .17 * noise(seed + 641, x, z, 12));
          double gap = style == null ? smooth((.104 - line) / .087) * smooth((tongue - .20) / .28)
              : smooth((.16 - line) / .14) * smooth((bed - snow - 66 + 36 * tongue) / 16.) * smooth((tongue - .20) / .28);
          int notch = (int) Math.round(gap * (10 + 5 * noise(seed + 642, x, z, 30)));
          bed -= notch;
          glacier = notch > 0 ? 5 : 9;
        }
      }
      if (cirque && water > bed && water >= snow - 32) glacier = 3;
      boolean scree = false;
      if (highlands && !protectBank && !meadow && glacier == 0 && bed > 152 && bed < snow + 18) {
        // Use the downslope side of the very same scarp that shaped the rock face.
        double foot = cliff;
        scree = foot < .10 && foot > -.09 + .06 * noise(seed + 650, x, z, 13);
      }
      if (naturalValleys
          && !protectBank
          && glacier == 0
          && !meadow
          && bed > 76
          && bed < trees + 30) {
        double scarp = noise(seed + 833, x, z, 56) + .23 * noise(seed + 834, x, z, 15);
        if (style != null
            ? Math.abs(scarp) < .03 + .055 * style.relief && noise(seed + 831, x, z, 86) > .03
            : Math.abs(scarp) < .085 || (riverDistance < 66 && noise(seed + 831, x, z, 172) > .48))
          scree = true;
      }
      return new Profile(
          bed,
          Math.max(bed, water),
          trees,
          snow,
          snow + 74 + (int) (11 * exposure),
          protectBank,
          falling,
          meadow,
          glacier,
          0,
          0,
          scree);
    }
    return new Profile(
        bed,
        Math.max(water, bed),
        (int) (compact ? 213 + 28 * t : 498 + 95 * t),
        (int) (compact ? 300 + 46 * t : 766 + 174 * t),
        (int) (compact ? 380 + 43 * t : 927 + 165 * t),
        protectBank,
        falling);
  }

  private double bend(long h, int u, int v) {
    // Match the width and center at each waterfall lip.
    if (Math.abs(v) == 649 || Math.abs(v) == 902) v -= Integer.signum(v);
    double path = 61 * noise(h + 45, u, v, 191) + 11 * noise(h + 46, u, v, 51);
    return style == null ? path : path + 16 * noise(h + 47, u, v, 237);
  }

  private boolean channel(
      Cache c,
      Climate.Sampler sampler,
      int cx,
      int cz,
      boolean swap,
      int center,
      int side,
      long h) {
    long key = BlockPos.asLong(cx, (center > 0 ? 4 : 0) + side, cz);
    byte old = c.streams.get(key);
    if (old != 0) return old == 1;
    boolean valid = true;
    for (int a = 352; a <= (alpine ? 1552 : 1152) && valid; a += 80) {
      int v = side * a, u = center + (int) Math.round(bend(h, center, v));
      // A perched lake needs room for the entire drop. Reject the course
      // as a unit if a native river would cut through its basin or its spillway.
      if (generation >= 15) {
        int x = cx + (swap ? v : u), z = cz + (swap ? u : v);
        if (c.foothills.valleyWidth(sampler, x, z) < (a < 560 ? 224 : 184)) {
          valid = false;
          break;
        }
      } else if (rolling && naturalValleys && a <= 1472) {
        int x = cx + (swap ? v : u), z = cz + (swap ? u : v);
        double distance = c.rivers.distance(sampler, x, z);
        if (c.foothills.rollingDistance(sampler, x, z, distance, c.seed) < (a < 560 ? 205 : 170)) {
          valid = false;
          break;
        }
      }
      for (int edge = -80; edge <= 80; edge += 80) {
        int x = cx + (swap ? v : u + edge), z = cz + (swap ? u + edge : v);
        if (c.land(sampler, x, z) < .62
            || (settings != null
                && sampler
                        .continentalness()
                        .compute(new DensityFunction.SinglePointContext(x, 64, z))
                    < -.105)) {
          valid = false;
          break;
        }
      }
    }
    if (c.streams.size() >= 256) c.streams.clear();
    c.streams.put(key, (byte) (valid ? 1 : 2));
    return valid;
  }

  static final int SUMMIT = 6;

  static boolean summitAt(Profile p, int y) {
    return p.surface == p.bed && !p.bank && y >= p.bed - 24 && y <= p.surface + 48
        && p.bed >= Math.max(256, p.snow) && y >= p.snow - 8;
  }

  int biome(Climate.Sampler sampler, int x, int y, int z) {
    Profile p = profile(sampler, x, z);
    if (p.bed < (compact ? 148 : 224) || y > p.surface + 48) return -1;
    // Keep the biome near actual dry ridges. Even a low snow setting must
    // not put a summit in the foothills, above a lake or down in a valley.
    if (generation >= 15 && summitAt(p, y)) return SUMMIT;
    if (y >= p.bed - 16) {
      if (p.feature == UntamedEarth.FOREST) return 0;
      if (p.feature == UntamedEarth.TALUS
          || p.feature == UntamedEarth.RIDGE
          || p.feature == UntamedEarth.CLIFF) return 4;
      if (p.feature >= UntamedEarth.BASIN && p.feature <= UntamedEarth.ASH) return 4;
      if (p.feature >= UntamedEarth.TONGUE && p.feature <= UntamedEarth.LAKE) return 5;
    }
    if (p.meadow && y >= p.bed - 8) return 1;
    if (y > p.ice) return 5;
    if (y > p.snow + (compact ? 20 : 65)) return 4;
    if (y > p.snow - (compact ? 28 : 90)) return 3;
    if (!originalBands && highlands && Math.abs(y - p.trees) <= 40) {
      long seed = cache(sampler).seed;
      double stand = .65 * noise(seed + 75, x, z, 46) + .35 * noise(seed + 76, x, z, 12);
      if (stand < (y - p.trees) / 40.) return 1;
      return y > p.trees - 17 ? 2 : 0;
    }
    if (!originalBands && alpine && Math.abs(y - p.trees) < 32) {
      double fringe = noise(cache(sampler).seed + 75, x, z, 46);
      if (y > p.trees + fringe * 16) return 1;
      if (y > p.trees - 22 + fringe * 11) return 2;
      return fringe > 0.35 ? 1 : 0;
    }
    if (y > p.trees) return 1;
    if (y > p.trees - (compact ? 26 : 85)) return 2;
    return noise(cache(sampler).seed + 49, x, z, 129) > .43 ? 1 : 0;
  }

  private Block crust(Profile p, long seed, int x, int z) {
    if (p.feature != 0) return UntamedEarth.crust(p, seed, x, z, generation);
    if (style != null && p.glacier == 0 && p.falling == 0 && p.archRoof == 0
        && (p.bank && p.bed < p.snow - 12 || p.bed <= 66) && p.bed >= 63) {
      double shore = noise(seed + 361, x, z, 24) + .23 * noise(seed + 362, x, z, 5);
      if (p.wet() || p.bed <= 64 || shore > .15)
        return shore < .22 && p.bed < 160 ? SAND : GRAVEL;
    }
    if (generation >= 2 && p.wet() && p.glacier == 0 && p.falling == 0 && p.surface < 200)
      return noise(seed + 360, x, z, 17) > .06 ? GRAVEL : CLAY;
    if (p.wet()) return p.glacier == 3 ? PACKED_ICE : STONE;
    if (p.scree) {
      long type = Terrain.hash(seed, x, 654, z);
      return (type & 3) == 0 ? GRAVEL : (type & 4) == 0 ? ANDESITE : STONE;
    }
    if (p.meadow) return GRASS_BLOCK;
    if (p.glacier > 0)
      return p.glacier == 5 || noise(seed + 645, x, z, 7) > .28 ? BLUE_ICE : PACKED_ICE;
    if (!originalBands && settings != null) {
      double fleck = noise(seed + 68, x, z, 36) + .32 * noise(seed + 69, x, z, 8);
      // Broad tongues of glacier ice with a snow margin, broken by exposed rock.
      double drift = noise(seed + 72, x, z, 145) + .32 * noise(seed + 73, x, z, 41);
      if (alpine) {
        double seam = Math.abs(noise(seed + 92, x, z, 185) + .18 * noise(seed + 93, x, z, 42));
        double depth = (p.ice - p.bed) / 125.;
        // Glaciers narrow into blue ice tongues along the sheltered side of the valley.
        if (depth < 1
            && p.bed > p.trees + 14
            && seam < .24 * (1 - Math.max(0, depth))
            && drift > .06 + .27 * depth)
          return fleck < -.08 || seam < .035 ? BLUE_ICE : PACKED_ICE;
        if (p.bed > p.trees + 6 && fleck > .42 && noise(seed + 94, x, z, 55) > .10)
          return fleck > .69 ? ANDESITE : STONE;
      }
      if (p.bed > p.ice - 39 * drift && drift > .06)
        return drift > .72 && fleck < 0 ? BLUE_ICE : PACKED_ICE;
      if (style != null) {
        if (weathered && p.bed > p.snow + 12
            && noise(seed + 1014, x, z, 73) + .38 * noise(seed + 1015, x, z, 13) > .49)
          return fleck > 0 ? ANDESITE : STONE;
        double margin = fleck * 26 + 9 * noise(seed + 71, x, z, 14);
        if (p.bed > p.snow + margin) return SNOW_BLOCK;
        if (p.bed > Math.min(p.trees + 16 + margin, p.snow + margin - 15))
          return fleck < -.23 ? ANDESITE : STONE;
        return GRASS_BLOCK;
      }
      if (p.bed > p.snow + fleck * 24 && fleck < .72) return SNOW_BLOCK;
      if (p.bed > p.trees + 14 + fleck * 22 || p.bed > p.snow - 18)
        return fleck < -.23 ? ANDESITE : STONE;
      return GRASS_BLOCK;
    }
    double patch = noise(seed + 68, x, z, 37) + .2 * noise(seed + 69, x, z, 9);
    if (p.bed > p.ice && patch > .22) return PACKED_ICE;
    if (p.bed > p.snow + patch * (compact ? 39 : 130)) return SNOW_BLOCK;
    if (p.bed > p.trees + (compact ? 18 : 58) + patch * (compact ? 22 : 75))
      return patch < -.28 ? ANDESITE : STONE;
    return GRASS_BLOCK;
  }

  // Continuous sub-horizontal galleries with a supported roof. Open naturally into
  // the flanks. A solid sill separates the streams and lakes from the galleries.
  private static int gallery(long seed, int x, int z, int band) {
    long s = seed + band * 157L;
    int across = (band & 1) == 0 ? x : z, along = (band & 1) == 0 ? z : x;
    double center = 128 + 72 * noise(s, along, 0, 318) + 16 * noise(s + 1, along, 0, 83);
    double r = 10 + 5 * noise(s + 2, x, z, 96);
    double dx = Math.floorMod(across + (int) (s & 255), 256) - center;
    if (Math.abs(dx) >= r) return 0;
    int floor = band * 96 + 32 + (int) (16 * noise(s + 3, x, z, 145));
    int height = (int) (1.25 * Math.sqrt(r * r - dx * dx));
    return (floor << 8) | height;
  }

  private int cut(Climate.Sampler sampler, long seed, int x, int z, Profile p, int band) {
    if (p.feature >= UntamedEarth.ISLAND
        || !caves
        || band < 2
        || (p.feature > 0 && p.feature <= UntamedEarth.BRIDGE)) return 0;
    int g = gallery(seed, x, z, band), end = (g >> 8) + (g & 255);
    if ((g & 255) == 0 || end > p.bed - (p.bank ? 32 : 3)) return 0;
    if (settings == null) return g;
    if (p.archRoof > 0 && end >= p.archFloor - 4 && (g >> 8) <= p.archRoof + 4) return 0;
    // A roof must reach solid hillside across the tunnel. Walk toward either
    // wall on a non-rising ceiling, using seeded heights even across chunk edges.
    for (int direction = -1; direction <= 1; direction += 2) {
      int roof = end;
      for (int i = 1; i <= 30; i++) {
        int u = x + ((band & 1) == 0 ? i * direction : 0),
            v = z + ((band & 1) == 0 ? 0 : i * direction);
        Profile adjacent = profile(sampler, u, v);
        if (adjacent.bed < roof + (alpine ? 1 : 0)) break;
        int next = gallery(seed, u, v, band), top = (next >> 8) + (next & 255);
        if ((next & 255) == 0 || top > adjacent.bed - (adjacent.bank ? 32 : 3)) return g;
        if (top > roof) break;
        roof = top;
      }
    }
    return 0;
  }

  private Block skin(Profile p, Block top, int x, int y, int z) {
    if (y > p.bed)
      return (p.feature == UntamedEarth.FLOW || p.feature == UntamedEarth.FLANK) ? LAVA : WATER;
    if (y == p.bed) return top;
    if (p.feature == UntamedEarth.MESA) return LivingPlanet.band(x, y, z);
    if (p.feature == UntamedEarth.FROZEN) return y >= p.bed - 3 ? WATER : PACKED_ICE;
    if (generation >= 1
        && p.feature == UntamedEarth.TONGUE
        && p.archRoof > 0
        && y >= p.archFloor - 2
        && y <= p.archRoof + 3
        && top == BLUE_ICE) return BLUE_ICE;
    if (p.island() || p.feature == UntamedEarth.FLANK) return y > p.bed - 6 ? BASALT : BLACKSTONE;
    if (weathered && y >= p.bed - 19 && y > 110 && !p.bank && p.glacier == 0
        && (top == STONE || top == ANDESITE || top == TUFF || top == COBBLESTONE)) {
      // Dipping beds under exposed rock. Use the same inexpensive field in base columns and chunks.
      int band = Math.floorMod(y + ((x + 2 * z) >> 5) + ((z - x) >> 6), 29);
      if (band < 3) return TUFF;
      if (band >= 13 && band <= 16) return ANDESITE;
    }
    if (p.feature == UntamedEarth.TALUS && y >= p.bed - 6) return ANDESITE;
    if (p.feature > 0 && p.feature <= UntamedEarth.ASH && y > p.bed - 18)
      return y > p.bed - 4 ? BASALT : BLACKSTONE;
    if (p.feature == UntamedEarth.BEACH && y > p.bed - 5) return SANDSTONE;
    if (y > p.bed - p.glacier)
      return p.feature == UntamedEarth.CASCADE && top == BLUE_ICE ? BLUE_ICE : PACKED_ICE;
    if (y >= p.bed - 3 && top == GRASS_BLOCK) return DIRT;
    if (y >= p.bed - 5 && (top == PACKED_ICE || top == BLUE_ICE)) return PACKED_ICE;
    return STONE;
  }

  private static BlockState state(Profile p, Block block, int y) {
    if (p.falling > 0 && y > p.surface - p.falling)
      return (p.feature == UntamedEarth.FLANK ? LAVA : WATER)
          .defaultBlockState()
          .setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, y == p.surface ? 1 : 8);
    return block.defaultBlockState();
  }

  // Only a seed-bound native generator can validate both banks and entrances.
  public Profile terrainProfile(NoiseBasedChunkGenerator gen, RandomState state, int x, int z) {
    var slope = profile(state.sampler(), x, z);
    if (generation < 13 || !naturalValleys || !caves || slope.bed >= 126) return slope;
    var cache = ValleyHeights.forWorker(gen, state);
    if (cache.passages == null) cache.passages = new RiverPassage.Plans();
    return cache.passages.at(gen, state, this, x, z).apply(slope, x, z);
  }

  private static boolean waterSurface(BlockState state) {
    return state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)
        || state.is(ICE)
        || state.is(FROSTED_ICE);
  }

  private static final net.minecraft.world.level.LevelHeightAccessor WATERLINE =
      net.minecraft.world.level.LevelHeightAccessor.create(56, 16);

  // Only sample a native waterline when a predicted mountain conflicts with
  // a low base height. The clipped query bypasses the Ascension overlay.
  public boolean openWater(
      net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator terrain,
      net.minecraft.world.level.levelgen.RandomState state,
      int x,
      int z) {
    if (!riverBanks) return false;
    if (generation >= 13 && terrainProfile(terrain, state, x, z).riverTunnel()) return false;
    var heights = naturalValleys ? ValleyHeights.forWorker(terrain, state) : null;
    if (heights != null) {
      int known = heights.water(x, z);
      if (known != 0) return known > 0;
    }
    var nativeColumn = terrain.getBaseColumn(x, z, WATERLINE, state);
    boolean open = waterSurface(nativeColumn.getBlock(62)) && nativeColumn.getBlock(63).isAir();
    if (heights != null) heights.water(x, z, open);
    return open;
  }

  // A low native valley can run between adjacent climate grid points. Validate
  // a suspect slope before either height shortcut returns a mountain there.
  public boolean valleyWater(
      net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator terrain,
      net.minecraft.world.level.levelgen.RandomState state,
      int x,
      int z) {
    if (!naturalValleys) return false;
    var ctx = new DensityFunction.SinglePointContext(x, 63, z);
    return state.sampler().depth().compute(ctx) < 0 && openWater(terrain, state, x, z);
  }

  public NoiseColumn column(NoiseColumn original, NoiseBasedChunkGenerator gen, RandomState random, int x, int z) {
    return column(original, random.sampler(), x, z, terrainProfile(gen, random, x, z));
  }

  public NoiseColumn column(NoiseColumn original, Climate.Sampler climate, int x, int z) {
    return column(original, climate, x, z, profile(climate, x, z));
  }

  private NoiseColumn column(NoiseColumn original, Climate.Sampler climate, int x, int z, Profile p) {
    if (p.surface <= 63 && !p.inlet() && !p.outlet()) return original;
    int base = 319;
    while (base > 0 && original.getBlock(base).isAir()) base--;
    if (p.inlet()) {
      if (base <= 62) return original;
      BlockState[] coast = new BlockState[127];
      for (int y = -64; y <= 62; y++)
        coast[y + 64] =
            y > p.bed
                ? WATER.defaultBlockState()
                : y == p.bed
                    ? crust(p, cache(climate).seed, x, z).defaultBlockState()
                    : y >= p.bed - 2 ? SANDSTONE.defaultBlockState() : original.getBlock(y);
      return new NoiseColumn(-64, coast);
    }
    if (p.outlet() && base > 62) base = Math.min(base, p.bed - 4);
    if (p.island() && base == 62) {
      while (base >= 15 && waterSurface(original.getBlock(base))) base--;
      if (base < 15 || !original.getBlock(base).blocksMotion()) return original;
    }
    if (base >= p.bed || (riverBanks && !p.riverTunnel() && base == 62 && waterSurface(original.getBlock(base))))
      return original;
    BlockState[] blocks = new BlockState[p.surface + 65];
    for (int y = -64; y <= base; y++) blocks[y + 64] = original.getBlock(y);
    if (p.coastalArch())
      for (int y = 56; y <= base && y < p.archRoof; y++) blocks[y + 64] = archChannel(y);
    long seed = cache(climate).seed;
    Block top = crust(p, seed, x, z);
    int g = 0;
    for (int y = base + 1; y <= p.surface; y++) {
      if (y == base + 1 || y % 96 == 0) g = cut(climate, seed, x, z, p, y / 96);
      int from = g >> 8, end = from + (g & 255);
      boolean hollow = y >= from && y < end && end <= p.bed - (p.bank ? 32 : 3);
      blocks[y + 64] = state(p, (hollow || p.window(y)) ? CAVE_AIR : skin(p, top, x, y, z), y);
    }
    return new NoiseColumn(-64, blocks);
  }

  private static BlockState archChannel(int y) {
    return (y > 62 ? AIR : y > 58 ? WATER : y == 58 ? GRAVEL : STONE).defaultBlockState();
  }

  public void build(ChunkAccess chunk, NoiseBasedChunkGenerator gen, RandomState random, boolean preview) {
    build(chunk, random.sampler(), gen, random, preview);
  }

  public void build(ChunkAccess chunk, Climate.Sampler sampler, boolean preview) {
    build(chunk, sampler, null, null, preview);
  }

  private void build(ChunkAccess chunk, Climate.Sampler sampler, NoiseBasedChunkGenerator gen,
      RandomState random, boolean preview) {
    if (chunk.getMaxBuildHeight() != ceiling) return;
    long seed = cache(sampler).seed;
    int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
    var pos = new BlockPos.MutableBlockPos();
    var sections = chunk.getSections();
    var floor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    var surface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
    for (int dz = 0; dz < 16; dz++)
      for (int dx = 0; dx < 16; dx++) {
        int x = x0 + dx, z = z0 + dz;
        Profile p = gen == null ? profile(sampler, x, z) : terrainProfile(gen, random, x, z);
        if (p.surface <= 63 && !p.inlet() && !p.outlet()) continue;
        int base = surface.getFirstAvailable(dx, dz) - 1;
        if (p.inlet()) {
          if (base <= 62) continue;
          Block bottom = crust(p, seed, x, z);
          for (int y = base; y >= p.bed - 2; y--) {
            Block block = y > 62 ? AIR : y > p.bed ? WATER : y == p.bed ? bottom : SANDSTONE;
            chunk.setBlockState(pos.set(x, y, z), block.defaultBlockState(), false);
          }
          continue;
        }
        if (p.outlet() && base > 62) {
          for (int y = base; y > p.surface; y--)
            chunk.setBlockState(pos.set(x, y, z), AIR.defaultBlockState(), false);
          base = Math.min(base, p.bed - 4);
        }
        if (base >= p.bed || base < 0) continue;
        // A tunnel window leaves the river and its air intact. Only a
        // verified crossing may span native river water in a new world.
        if (p.island() && base == 62) {
          int anchor = floor.getFirstAvailable(dx, dz) - 1;
          if (anchor < 15 || !chunk.getBlockState(pos.set(x, anchor, z)).blocksMotion()) continue;
          base = anchor;
        }
        if (riverBanks && !p.riverTunnel() && base == 62 && waterSurface(chunk.getBlockState(pos.set(x, base, z))))
          continue;
        if (p.coastalArch())
          for (int y = 56; y <= base && y < p.archRoof; y++)
            chunk.setBlockState(pos.set(x, y, z), archChannel(y), false);
        Block top = crust(p, seed, x, z);
        for (int lo = base + 1; lo <= p.surface; ) {
          int band = lo / 96, hi = Math.min(p.surface, band * 96 + 95);
          int g = preview ? 0 : cut(sampler, seed, x, z, p, band);
          int from = g >> 8, end = from + (g & 255);

          long ore = 0;
          for (int y = lo; y <= hi; y++) {
            if (!preview && y >= 320 && (y == lo || (y & 1) == 0))
              ore = Terrain.hash(seed, x >> 1, y >> 1, z >> 1);
            if (p.window(y) || (y >= from && y < end && end <= p.bed - 3)) continue;
            Block block = skin(p, top, x, y, z);
            if (block == STONE && y > 319 && y < p.bed - 3 && !preview) {
              if ((ore & 255) == 0) block = IRON_ORE;
              else if ((ore & 2047) == 1
                  && (ore >>> 16 & 7) == (dx & 1) + 2 * (dz & 1) + 4 * (y & 1)) block = EMERALD_ORE;
            }
            sections[chunk.getSectionIndex(y)].setBlockState(
                dx, y & 15, dz, state(p, block, y), false);
          }
          lo = hi + 1;
        }
        floor.update(dx, p.bed, dz, top.defaultBlockState());
        surface.update(dx, p.surface, dz, skin(p, top, x, p.surface, z).defaultBlockState());
        if (!preview && weathered && p.feature == UntamedEarth.FOREST && p.bed < peak
            && (top == GRASS_BLOCK || top == PODZOL)
            && (Terrain.hash(seed, x, 551, z) & 31) == 0 && noise(seed + 316, x, z, 21) > .05)
          chunk.setBlockState(pos.set(x, p.bed + 1, z), SWEET_BERRY_BUSH.defaultBlockState(), false);
        if (!preview && p.feature == UntamedEarth.FLOWERS) {
          long flower = Terrain.hash(seed, x, 51, z);
          if ((flower & 7) == 0 && noise(seed + 315, x, z, 15) > .02) {
            Block bloom =
                switch ((int) (flower >>> 8 & (weathered ? 7 : 3))) {
                  case 4 -> AZURE_BLUET;
                  case 5 -> POPPY;
                  case 6 -> WHITE_TULIP;
                  case 0 -> CORNFLOWER;
                  case 1 -> ALLIUM;
                  case 2 -> OXEYE_DAISY;
                  default -> DANDELION;
                };
            chunk.setBlockState(pos.set(x, p.bed + 1, z), bloom.defaultBlockState(), false);
          }
        }
        if (!preview
            && generation >= 1
            && p.feature == UntamedEarth.ASH
            && top == COARSE_DIRT
            && (Terrain.hash(seed, x, 561, z) & 31) == 0)
          chunk.setBlockState(pos.set(x, p.bed + 1, z), DEAD_BUSH.defaultBlockState(), false);
        if (p.wet() && !preview && p.feature != UntamedEarth.FLANK)
          chunk.markPosForPostprocessing(pos.set(x, p.surface, z));
      }
  }
}
