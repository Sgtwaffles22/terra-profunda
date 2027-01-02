package terra;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.*;

/** Native elevation samples scoped to the current DH rough surface pass. */
public final class PreviewGrid implements AutoCloseable {
  private static final ThreadLocal<PreviewGrid> ACTIVE = new ThreadLocal<>();
  private final PreviewGrid previous;
  private final int step;
  // Keep one strip of tiles. DH scans each row in order and reuses the
  // same chunks on subsequent rows. Exact keys make eviction order harmless.
  private static final int SLOTS = 32;
  private final long[] keys = new long[SLOTS];
  private final int[][] tiles = new int[SLOTS][];
  // Coarse samples retain four words per column, only for the current pass.
  private final long[][] bands = new long[SLOTS][];
  private final RandomState owner;
  private final NoiseBasedChunkGenerator terrain;

  public PreviewGrid(NoiseBasedChunkGenerator terrain, RandomState state, int detail) {
    previous = ACTIVE.get();
    this.terrain = terrain;
    this.owner = state;
    step = 2 << detail;
    ACTIVE.set(this);
  }

  @Override
  public void close() {
    if (previous == null) ACTIVE.remove();
    else ACTIVE.set(previous);
  }

  public static int surface(
      NoiseBasedChunkGenerator gen,
      RandomState state,
      LevelHeightAccessor bounds,
      Ascension model,
      int x,
      int z) {
    PreviewGrid grid = ACTIVE.get();
    if (grid != null
        && grid.owner == state
        && grid.terrain == gen
        && bounds.getMinBuildHeight() == Depth.BEYOND
        && bounds.getMaxBuildHeight() == model.ceiling
        && ((x | z) & (grid.step - 1)) == 0) {
      int slot = grid.tile(x, z);
      int index = (x & 15) / grid.step
          + (z & 15) / grid.step * (16 / grid.step);
      int sample = grid.tiles[slot][index];
      // A confirmed passage exposes the ridge above the river to distant views.
      if (sample == 63 && model.riverBanks) {
        var p = model.terrainProfile(gen, state, x, z);
        if (p.riverTunnel()) return p.surface() + 1;
        if (!p.island()) return 63;
      }
      int nativeY = Math.abs(sample);
      // Single-block shelves and gaps in the first cell still need a full query.
      // A negative sample records a break, not proof that the cap is floating.
      if (sample >= 66 || nativeY > 72) {
        var p = model.terrainProfile(gen, state, x, z);
        if (p.inlet()) return 63;
        if (p.outlet() || p.surface() > 63 && p.surface() + 1 >= nativeY) return p.surface() + 1;
        if (sample > 0) return nativeY;
        int h = HighlandSupport.correctedGap(gen, state, x, z, nativeY, grid.bands[slot], index);
        return p.surface() > 63 ? Math.max(p.surface() + 1, h) : h;
      }
    }
    return gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, bounds, state);
  }

  private int tile(int x, int z) {
    long key = net.minecraft.world.level.ChunkPos.asLong(x >> 4, z >> 4);
    int slot = ((x >> 4) + (z >> 4)) & (SLOTS - 1);
    int[] heights = tiles[slot];
    if (heights == null || keys[slot] != key) {
      if (heights == null) {
        heights = new int[256 / (step * step)];
        if (step >= 4) bands[slot] = new long[heights.length * 4];
      } else {
        tiles[slot] = null; // Never publish a partially refilled tile on an exception.
        java.util.Arrays.fill(heights, 0);
        if (bands[slot] != null) java.util.Arrays.fill(bands[slot], 0L);
      }
      WaterlineCell.preview(terrain, owner, x & ~15, z & ~15, step, heights, bands[slot]);
      keys[slot] = key;
      tiles[slot] = heights;
    }
    return slot;
  }
}
