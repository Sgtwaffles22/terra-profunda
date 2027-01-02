package terra;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.util.function.IntBinaryOperator;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

/** One scratch map per structure start. Only cache unclipped heights, never a chunk reference. */
final class FoundationSurvey {
  private final GenerationContext context;
  private final Strata source;
  // One bounded grade buffer per start, not per house.
  private final int[] previous = new int[13];
  private final Long2IntOpenHashMap heights = new Long2IntOpenHashMap();

  FoundationSurvey(GenerationContext context, Strata source) {
    this.context = context;
    this.source = source;
    heights.defaultReturnValue(Integer.MIN_VALUE);
  }

  private int sample(LevelHeightAccessor band, int x, int z) {
    long key = ChunkPos.asLong(x, z);
    int value = heights.get(key);
    if (value != Integer.MIN_VALUE) return value;
    value = SurfaceFoundations.height(context, source, band, x, z);
    if (value >= band.getMinBuildHeight() && value < band.getMaxBuildHeight() - 1)
      heights.put(key, value);
    return value;
  }

  boolean supported(StructurePiece piece, boolean village) {
    BoundingBox box = piece.getBoundingBox();
    var center = box.getCenter();
    int x = center.getX(), z = center.getZ();
    // Rigid jigsaw pieces already carry an approximate grade. A clipped
    // prediction needs a full center measurement before judging the slope.
    int y = Integer.MIN_VALUE;
    if (piece instanceof PoolElementStructurePiece pool) {
      int guess = box.minY() + pool.getGroundLevelDelta();
      int lo = (guess - 12) & ~7;
      y = sample(LevelHeightAccessor.create(lo, 32), x, z);
      if (y <= lo || y >= lo + 31) y = Integer.MIN_VALUE;
    }
    if (y == Integer.MIN_VALUE) y = sample(context.heightAccessor(), x, z);
    if (y < 48) return false;
    int anchor = y;
    var band = LevelHeightAccessor.create((y - 12) & ~7, 32);
    IntBinaryOperator ground = (u, v) -> u == x && v == z ? anchor : sample(band, u, v);
    if (source.ascension && source.mountains.settings != null && anchor >= 128) {
      if (piece instanceof PoolElementStructurePiece pool
          && Math.abs(box.minY() + pool.getGroundLevelDelta() - anchor) > 4) return false;
      // Coarse checks can miss a one-block ledge, a gully or a spillway.
      // Inspect every column plus a rim before registering a mountain building.
      if (!fitsMountain(
          box,
          anchor,
          (a, b) -> {
            var p = source.mountains.profile(context.randomState().sampler(), a, b);
            if (p.bank() || p.wet()) return Integer.MIN_VALUE;
            return p.bed() >= 320 ? p.bed() : ground.applyAsInt(a, b);
          })) return false;
    }
    return village ? fitsVillage(box, ground, previous) : SurfaceFoundations.fits(box, ground);
  }

  static boolean fitsMountain(BoundingBox box, int anchor, IntBinaryOperator ground) {
    int width = box.getXSpan() + 4, length = box.getZSpan() + 4;
    // Bound work for oversized third-party pieces.
    if (width > 128 || length > 128) return false;
    int[] last = new int[width];
    int low = anchor, high = anchor;
    for (int dz = 0; dz < length; dz++) {
      int left = anchor;
      for (int dx = 0; dx < width; dx++) {
        int y = ground.applyAsInt(box.minX() - 2 + dx, box.minZ() - 2 + dz);
        if (y < anchor - 3
            || y > anchor + 3
            || dx > 0 && Math.abs(y - left) > 1
            || dz > 0 && Math.abs(y - last[dx]) > 1) return false;
        high = Math.max(y, high);
        low = Math.min(y, low);
        if (high - low > 4) return false;
        last[dx] = left = y;
      }
    }
    return true;
  }

  // A long, even hillside can exceed eight blocks across the entire
  // footprint. Compare adjacent samples as well as the total relief.
  static boolean fitsVillage(BoundingBox box, IntBinaryOperator ground) {
    return fitsVillage(box, ground, new int[13]);
  }

  private static boolean fitsVillage(BoundingBox box, IntBinaryOperator ground, int[] previous) {
    int x0 = box.minX() - 1, z0 = box.minZ() - 1;
    int width = box.getXSpan() + 1, depth = box.getZSpan() + 1;
    int nx = Math.min(12, (width + 3) / 4), nz = Math.min(12, (depth + 3) / 4);
    int anchor = ground.applyAsInt(box.getCenter().getX(), box.getCenter().getZ());
    int min = anchor, max = anchor;
    // The first row writes every used slot before a later row reads it.
    for (int a = 0; a <= nx; a++) {
      int left = anchor;
      for (int b = 0; b <= nz; b++) {
        int v = ground.applyAsInt(x0 + a * width / nx, z0 + b * depth / nz);
        if (Math.abs(v - anchor) > 8
            || (a > 0 && Math.abs(v - previous[b]) > 6)
            || (b > 0 && Math.abs(v - left) > 6)) return false;
        min = Math.min(min, v);
        max = Math.max(max, v);
        if (max - min > 12) return false;
        previous[b] = left = v;
      }
    }
    return true;
  }
}
