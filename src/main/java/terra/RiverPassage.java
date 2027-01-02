package terra;

import java.util.HashMap;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** A small mountain saddle across a continuous native river. Never load neighboring chunks. */
final class RiverPassage {
  private static final int REGION = 192, HALF = 44, MAX_SPAN = 56;
  private static final RiverPassage NONE = new RiverPassage(0, 0, false, 0);
  private final int x, z, height;
  private final boolean acrossZ;
  private final int[] left = new int[2 * HALF + 1], right = new int[2 * HALF + 1];
  private final int[] low = new int[2 * HALF + 1], high = new int[2 * HALF + 1];
  private int start, end;
  private long seed;

  private RiverPassage(int x, int z, boolean acrossZ, int height) {
    this.x = x;
    this.z = z;
    this.acrossZ = acrossZ;
    this.height = height;
  }

  // Scoped to the worker's existing generator and RandomState cache. Plans never retain either.
  static final class Plans {
    private final RiverPassage[] plans = new RiverPassage[256];
    private final long[] keys = new long[256];

    RiverPassage at(NoiseBasedChunkGenerator gen, RandomState state, Ascension model, int x, int z) {
      int i = Math.floorDiv(x, REGION), j = Math.floorDiv(z, REGION);
      // Spread long DH rows and columns across the whole table. The odd stride
      // cycles through all 256 slots in either direction before repeating.
      int slot = (i + 99 * j) & 255;
      long key = ChunkPos.asLong(i, j);
      if (plans[slot] == null || keys[slot] != key) {
        plans[slot] = find(gen, state, model, i * REGION + 96, j * REGION + 96);
        keys[slot] = key;
      }
      return plans[slot];
    }
  }

  private static RiverPassage find(
      NoiseBasedChunkGenerator gen, RandomState state, Ascension model, int cx, int cz) {
    var climate = state.sampler();
    if (gen.getSeaLevel() != 63 || model.ridge(climate, cx, cz) < 98) return NONE;
    // Pick an inland river where the ridge would otherwise rise above the floodplain.
    // Reject shorelines, lakes and lowlands even if their water elevation is identical.
    int x = 0, z = 0, peak = 0;
    double best = Double.NEGATIVE_INFINITY;
    for (int a = cx - 48; a <= cx + 48; a += 16)
      for (int b = cz - 48; b <= cz + 48; b += 16) {
        var at = new SinglePointContext(a, 63, b);
        double river = Math.abs(climate.weirdness().compute(at));
        if (river > .065 || climate.depth().compute(at) >= -.018
            || climate.continentalness().compute(at) < .015) continue;
        int h = model.ridge(climate, a, b);
        double score = h - 510 * river - .35 * (Math.abs(a - cx) + Math.abs(b - cz));
        if (h < 136 || score <= best
            || !gen.getBiomeSource().getNoiseBiome(a >> 2, 15, b >> 2, climate).is(BiomeTags.IS_RIVER))
          continue;
        best = score;
        x = a;
        z = b;
        peak = h;
      }
    if (peak == 0) return NONE;
    var survey = new Survey(gen, state);
    if (survey.cell(x, z) != WATER) return NONE;
    RiverPassage chosen = NONE;
    for (int axis = 0; axis < 2; axis++) {
      var p = new RiverPassage(x, z, axis == 1, Math.min(49, (peak - 63) / 3));
      if (!p.trace(survey, model)) continue;
      if (chosen == NONE || p.width(0) < chosen.width(0)) chosen = p;
    }
    return chosen;
  }

  // Water and dry supports are measured from the same native density cells as the chunk.
  // Unknown cells (ice overhangs, cavities or unsupported generators) cannot anchor a roof.
  static final byte WATER = 1, LAND = 2;
  private record Survey(NoiseBasedChunkGenerator gen, RandomState state, HashMap<Long, byte[]> tiles) {
    Survey(NoiseBasedChunkGenerator gen, RandomState state) {
      this(gen, state, new HashMap<>());
    }

    byte cell(int x, int z) {
      long key = ChunkPos.asLong(x >> 4, z >> 4);
      byte[] tile = tiles.get(key);
      if (tile == null) {
        tile = WaterlineCell.passage(gen, state, x & ~15, z & ~15);
        tiles.put(key, tile);
      }
      return tile[(x & 15) + 16 * (z & 15)];
    }
  }

  private byte cell(Survey survey, int along, int across) {
    return survey.cell(x + (acrossZ ? along : across), z + (acrossZ ? across : along));
  }

  private int width(int along) {
    return right[along + HALF] - left[along + HALF] + 1;
  }

  private boolean row(Survey survey, int along, int previous) {
    int center = 0;
    if (along != 0) {
      center = (left[previous + HALF] + right[previous + HALF]) / 2;
    }
    if (cell(survey, along, center) != WATER) return false;
    int lo = center, hi = center;
    while (lo > -38 && cell(survey, along, lo - 1) == WATER) lo--;
    while (hi < 38 && cell(survey, along, hi + 1) == WATER) hi++;
    if (lo <= -38 || hi >= 38 || hi - lo + 1 < 5 || hi - lo + 1 > MAX_SPAN) return false;
    if (along != 0 && Math.min(hi, right[previous + HALF])
        - Math.max(lo, left[previous + HALF]) < 3) return false;
    for (int d = 1; d <= 3; d++)
      if (cell(survey, along, lo - d) != LAND || cell(survey, along, hi + d) != LAND) return false;
    left[along + HALF] = lo;
    right[along + HALF] = hi;
    return true;
  }

  private boolean trace(Survey survey, Ascension model) {
    if (!row(survey, 0, 0)) return false;
    int first = 0, last = 0;
    while (first > -HALF && row(survey, first - 1, first)) first--;
    while (last < HALF && row(survey, last + 1, last)) last++;
    // Verify the channel continues into at least six open rows beyond BOTH portals.
    if (first > -12 || last < 12 || last - first < 44) return false;
    seed = Strata.climateSalt(survey.state.sampler());
    start = first + 6;
    end = last - 6;
    // Each row of possible boat centers is an interval. Consecutive intervals
    // must overlap, including a one-block margin on every side of the boat.
    int lastLo = -HALF, lastHi = HALF;
    for (int i = first + 1; i < last; i++) {
      int k = i + HALF;
      int lo = 1 + Math.max(left[k], Math.max(left[k - 1], left[k + 1]));
      int hi = Math.min(right[k], Math.min(right[k - 1], right[k + 1])) - 1;
      if (Math.max(lo, lastLo) > Math.min(hi, lastHi)) return false;
      lastLo = lo;
      lastHi = hi;
      // Follow each bank outwards only as far as continuous ground.
      // A sandbar beyond a second stretch of water cannot become a pillar.
      low[k] = left[k] - 3;
      high[k] = right[k] + 3;
      while (low[k] > -HALF && cell(survey, i, low[k] - 1) == LAND) low[k]--;
      while (high[k] < HALF && cell(survey, i, high[k] + 1) == LAND) high[k]++;
      if (i < start || i > end) continue;
      // Never interrupt a hanging lake, a spillway or a separate high ridge.
      for (int a = left[k] - 3; a <= right[k] + 3; a++) {
        var slope = model.profile(survey.state.sampler(), x + (acrossZ ? i : a), z + (acrossZ ? a : i));
        if (slope.wet() || slope.bank() || slope.bed() >= 79) return false;
      }
    }
    return true;
  }

  Ascension.Profile apply(Ascension.Profile nativeSlope, int bx, int bz) {
    if (this == NONE) return nativeSlope;
    int along = acrossZ ? bx - x : bz - z, across = acrossZ ? bz - z : bx - x;
    if (along <= start - 6 || along >= end + 6 || Math.abs(across) >= HALF) return nativeSlope;
    int k = along + HALF;
    if (across < low[k] || across > high[k]) return nativeSlope;
    int depth = Math.min(across - left[k], right[k] - across);
    int mouth = Math.min(along - start, end - along);
    double wave = Relief.noise(seed + 243, bx, bz, 14);
    double fold = Relief.noise(seed + 244, bx, bz, 27);
    int roof = 0;
    if (depth >= 0) {
      // Recess the crown into each hillside. Keep the first two blocks
      // beside a bank attached, even where a turn meets the portal.
      if (mouth < 0 || (depth > 1 && mouth < Math.min(8, depth * (.45 + .15 * wave))))
        return nativeSlope;
      roof = 68 + Math.clamp((int) Math.round(depth * .45 + 1.5 * wave), 0, 5);
    }

    // Round the rock into each adjoining slope. The shear and low-frequency
    // variation carry a ridge across the water without a symmetric dome.
    double edge = Math.min(across - low[k], high[k] - across);
    double flank = Relief.smooth(Math.max(0, edge - 1) / 15.);
    double apron = Relief.smooth((mouth + 6) / 7.);
    double t = (2. * along - start - end) / (end - start);
    double ridge = t + .19 * fold + .22 * across / HALF;
    double rise = (height - 16 + 9 * fold + 3 * wave) * Relief.smooth(1 - ridge * ridge);
    double bank = Relief.smooth((depth + 16) / 14.) * Relief.smooth((HALF - Math.abs(across)) / 8.);
    double cover = 17 + 3 * fold + 2 * wave;
    double silhouette = apron * (cover * Math.max(bank, flank) + rise * flank);
    int bed = 62 + (int) Math.round(silhouette);
    if (mouth >= 0 && depth >= -3) bed = Math.max(bed, Math.max(76, roof + 6));
    if (bed <= 63 || nativeSlope.wet() || nativeSlope.bank()) return nativeSlope;
    if (nativeSlope.bed() >= bed && roof == 0) return nativeSlope;
    bed = Math.max(bed, nativeSlope.bed());
    return new Ascension.Profile(bed, bed, 210, 300, 380, false, 0,
        false, 0, roof == 0 ? 0 : 63, roof, false);
  }
}
