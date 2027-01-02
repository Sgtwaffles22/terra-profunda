package terra;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;

/**
 * The wide continent spline can put separate solid bands above the sky line. Trace solid intervals
 * instead of individual voxels. Sample the native column across borders to avoid loading chunks or
 * depending on generation order.
 */
public final class HighlandSupport {
  private static final int BASE = 64, TOP = 319, MAX_RUNS = 1024;
  private static final LevelHeightAccessor SLICE = LevelHeightAccessor.create(BASE, 256);
  private static final LevelHeightAccessor BELOW = LevelHeightAccessor.create(-64, 128);
  // Cell-aligned native density samples. These slices never limit DH's own scan.
  private static final LevelHeightAccessor[] SHORT = new LevelHeightAccessor[16];

  static {
    for (int i = 0; i < SHORT.length; i++) SHORT[i] = LevelHeightAccessor.create(BASE, (i + 1) * 8);
  }

  private static final ThreadLocal<HighlandSupport> LOCAL = new ThreadLocal<>();
  private final WeakReference<RandomState> owner;
  private final WeakReference<NoiseBasedChunkGenerator> terrain;
  private final Long2ObjectOpenHashMap<Run[]> columns = new Long2ObjectOpenHashMap<>();
  private final int runLimit;
  private final Run[] scratch = new Run[128];
  private final long[] recent = new long[64];
  private final long[] mask = new long[64];
  private final ArrayList<Run> pending = new ArrayList<>();
  private static final Run[] EMPTY = new Run[0];

  private static final class Run {
    final int x, z, low, high;
    int status; // 0 unknown, 1 enqueued, 2 supported, 3 detached

    Run(int x, int z, int low, int high) {
      this.x = x;
      this.z = z;
      this.low = low;
      this.high = high;
      if (low == BASE) status = 2;
    }
  }

  private HighlandSupport(NoiseBasedChunkGenerator g, RandomState r) {
    runLimit =
        g.getBiomeSource() instanceof Strata s && s.ascension && s.mountains.naturalValleys
            ? (s.mountains.settings.untamed().equals(Landforms.OFF)
                    ? 2
                    : s.mountains.generation > 0 ? 4 : 3)
                * MAX_RUNS
            : MAX_RUNS;
    terrain = new WeakReference<>(g);
    owner = new WeakReference<>(r);
  }

  private static HighlandSupport survey(NoiseBasedChunkGenerator g, RandomState r) {
    HighlandSupport a = LOCAL.get();
    if (a == null || !a.owner.refersTo(r) || !a.terrain.refersTo(g))
      LOCAL.set(a = new HighlandSupport(g, r));
    if (a.columns.size() > 4096) a.columns.clear();
    return a;
  }

  private Run[] at(NoiseBasedChunkGenerator g, RandomState s, int x, int z) {
    long key = ChunkPos.asLong(x, z);
    Run[] spans = columns.get(key);
    if (spans != null) return spans;
    // Connected-component walks revisit adjoining columns. Interpolate the
    // sixteen columns together, without keeping a noise chunk or its aquifer.
    // Also batch dense neighboring height requests. Keep sparse preview queries single.
    boolean dense =
        !pending.isEmpty()
            || ((x & 3) != 0 && columns.containsKey(ChunkPos.asLong(x - 1, z)))
            || ((z & 3) != 0 && columns.containsKey(ChunkPos.asLong(x, z - 1)));
    if (dense && WaterlineCell.support(g, s, SLICE, x, z, mask)) {
      rememberBatch(x & ~3, z & ~3, 1);
      return columns.get(key);
    }
    return remember(key, x, z, g.getBaseColumn(x, z, SLICE, s));
  }

  private void rememberBatch(int x, int z, int step) {
    for (int pos = 0; pos < 16; pos++) {
      int bx = x + step * (pos & 3), bz = z + step * (pos >> 2);
      long k = ChunkPos.asLong(bx, bz);
      if (columns.containsKey(k)) continue;
      rememberMask(k, bx, bz, pos);
    }
  }

  private void rememberMask(long k, int bx, int bz, int pos) {
    int count = 0;
    for (int y = TOP; y >= BASE; ) {
      if (!solid(pos, y)) {
        y--;
        continue;
      }
      int hi = y--;
      while (y >= BASE && solid(pos, y)) y--;
      scratch[count++] = new Run(bx, bz, y + 1, hi);
    }
    columns.put(k, count == 0 ? EMPTY : java.util.Arrays.copyOf(scratch, count));
  }

  private Run[] remember(long key, int x, int z, NoiseColumn col) {
    int count = 0;
    for (int y = TOP; y >= BASE; ) {
      if (!col.getBlock(y).blocksMotion()) {
        y--;
        continue;
      }
      int top = y--;
      while (y >= BASE && col.getBlock(y).blocksMotion()) y--;
      scratch[count++] = new Run(x, z, y + 1, top);
    }
    Run[] spans = count == 0 ? EMPTY : java.util.Arrays.copyOf(scratch, count);
    columns.put(key, spans);
    return spans;
  }

  private boolean solid(int pos, int y) {
    return (mask[pos * 4 + ((y - BASE) >> 6)] & (1L << (y & 63))) != 0;
  }

  private boolean floating(NoiseBasedChunkGenerator g, RandomState s, Run start) {
    if (start.status != 0) return start.status == 3;
    start.status = 1;
    pending.add(start);
    int answer = 3;
    boolean complete = false;
    try {
      search:
      for (int i = 0; i < pending.size(); i++) {
        Run r = pending.get(i);
        for (int side = 0; side < 4; side++) {
          int x = r.x + (side == 0 ? -1 : side == 1 ? 1 : 0);
          int z = r.z + (side == 2 ? -1 : side == 3 ? 1 : 0);
          for (Run other : at(g, s, x, z)) {
            if (other.low > r.high || other.high < r.low || other.status == 1) continue;
            // Preserve large or ambiguous terrain rather than severing a bridge.
            if (other.status == 2 || pending.size() >= runLimit) {
              answer = 2;
              break search;
            }
            other.status = 1;
            pending.add(other);
          }
        }
      }
      complete = true;
      return answer == 3;
    } finally {
      for (Run r : pending) r.status = complete ? answer : 0;
      pending.clear();
    }
  }

  // Only test elevated columns with a real air break. This runs immediately
  // before surface materials, carvers, decorations and Ascension additions.
  public static void clean(ChunkAccess chunk, NoiseBasedChunkGenerator g, RandomState s) {
    if (!(g.getBiomeSource() instanceof Strata source)
        || !source.modern
        || source.oceanShape.isEmpty()) return;
    var cursor = new BlockPos.MutableBlockPos();
    for (int dz = 0; dz < 16; dz++)
      for (int dx = 0; dx < 16; dx++) {
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, dx, dz);
        if (top <= BASE || top > TOP) continue;
        int x = chunk.getPos().getMinBlockX() + dx, z = chunk.getPos().getMinBlockZ() + dz;
        int y = top;
        while (y >= BASE && !chunk.getBlockState(cursor.set(x, y, z)).isAir()) y--;
        if (y < BASE) continue;
        var a = survey(g, s);
        for (Run r : a.at(g, s, x, z)) {
          if (r.high > top || r.low <= BASE || !a.floating(g, s, r)) continue;
          for (int h = r.high; h >= r.low; h--) {
            var state = chunk.getBlockState(cursor.set(x, h, z));
            if (state.is(Blocks.STONE))
              chunk.setBlockState(cursor, Blocks.AIR.defaultBlockState(), false);
          }
        }
      }
  }

  public static void cleanColumn(
      NoiseBasedChunkGenerator g, RandomState s, int x, int z, NoiseColumn col) {
    if (!(g.getBiomeSource() instanceof Strata source)
        || !source.modern
        || source.oceanShape.isEmpty()) return;
    int y = TOP;
    while (y >= BASE && col.getBlock(y).isAir()) y--;
    while (y >= BASE && !col.getBlock(y).isAir()) y--;
    if (y < BASE) return;
    var a = survey(g, s);
    long key = ChunkPos.asLong(x, z);
    Run[] runs = a.columns.get(key);
    if (runs == null) runs = a.remember(key, x, z, col);
    for (Run r : runs)
      if (a.floating(g, s, r)) {
        for (int h = r.low; h <= r.high; h++)
          if (col.getBlock(h).is(Blocks.STONE)) col.setBlock(h, Blocks.AIR.defaultBlockState());
      }
  }

  public static int corrected(NoiseBasedChunkGenerator g, RandomState s, int x, int z, int height) {
    // Avoid constructing a full chunk sampler for isolated preview requests.
    // A second grid node in the same chunk amortizes the native interpolation.
    if (height > BASE + 1
        && height <= TOP + 1
        && ((x | z) & 3) == 0
        && g.getBiomeSource() instanceof Strata source
        && source.modern
        && source.oceanShape.isPresent()) {
      var a = survey(g, s);
      long tile = ChunkPos.asLong(x >> 4, z >> 4);
      int slot = ((x >> 4) * 31 + (z >> 4)) & 63;
      if (a.recent[slot] == tile
          && !a.columns.containsKey(ChunkPos.asLong(x, z))
          && WaterlineCell.grid(g, s, SLICE, x & ~15, z & ~15, a.mask))
        a.rememberBatch(x & ~15, z & ~15, 4);
      a.recent[slot] = tile;
    }
    return corrected(g, s, x, z, height, Heightmap.Types.WORLD_SURFACE_WG);
  }

  public static int corrected(
      NoiseBasedChunkGenerator g, RandomState s, int x, int z, int height, Heightmap.Types type) {
    return corrected(g, s, x, z, height, type, false);
  }

  // The preview already observed a break below the surface. Skip only the
  // short continuity probe, never the walk that can prove lateral support.
  static int correctedGap(
      NoiseBasedChunkGenerator g, RandomState s, int x, int z, int height, long[] bands, int index) {
    if (bands != null
        && g.getBiomeSource() instanceof Strata source
        && source.modern && source.oceanShape.isPresent()) {
      var a = survey(g, s);
      long key = ChunkPos.asLong(x, z);
      if (!a.columns.containsKey(key)) {
        System.arraycopy(bands, 4 * index, a.mask, 0, 4);
        a.rememberMask(key, x, z, 0);
      }
    }
    return corrected(g, s, x, z, height, Heightmap.Types.WORLD_SURFACE_WG, true);
  }

  private static int corrected(
      NoiseBasedChunkGenerator g,
      RandomState s,
      int x,
      int z,
      int height,
      Heightmap.Types type,
      boolean knownGap) {
    if (height <= BASE + 1
        || height > TOP + 1
        || !(g.getBiomeSource() instanceof Strata source)
        || !source.modern
        || source.oceanShape.isEmpty()) return height;
    var a = survey(g, s);
    // Prove continuity down to Y64 before constructing a full interval graph.
    // Only a positive proof is conclusive. A gap, uncertain rough height or
    // unusual noise layout takes the exact cross-chunk path.
    int cell = (height - 1 - BASE) >> 3;
    if (!knownGap
        && cell < SHORT.length
        && !a.columns.containsKey(ChunkPos.asLong(x, z))
        && g.generatorSettings().value().noiseSettings().getCellHeight() == 8) {
      NoiseColumn col = g.getBaseColumn(x, z, SHORT[cell], s);
      int y = height - 1;
      while (y >= BASE && col.getBlock(y).blocksMotion()) --y;
      if (y < BASE) return height;
    }
    Run[] spans = a.at(g, s, x, z);
    if (spans.length == 0 || !a.floating(g, s, spans[0])) return height;
    for (int i = 1; i < spans.length; i++)
      if (!a.floating(g, s, spans[i])) return spans[i].high + 1;
    return g.getBaseHeight(x, z, type, BELOW, s);
  }
}
