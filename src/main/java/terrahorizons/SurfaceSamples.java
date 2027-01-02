package terrahorizons;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Exact climate inputs within a single synchronous surface pass on one DH worker. */
public final class SurfaceSamples implements AutoCloseable {
  private static final ThreadLocal<SurfaceSamples> CURRENT = new ThreadLocal<>();
  private static final ThreadLocal<Climate.TargetPoint[]> DETAIL = new ThreadLocal<>();
  private record Tile(Climate.TargetPoint[] points, long[] keys) {}
  private static final ThreadLocal<Tile> ROUGH = new ThreadLocal<>();
  private Tile tile;
  private final SurfaceSamples previous;
  private final ChunkAccess chunk;
  private final int originX, originZ;
  private Climate.Sampler owner;
  private Climate.TargetPoint[] points;

  // A rough tile samples neighboring columns at two-block spacing. They often
  // refer to the same climate quart. Keep coordinates, never biome choices or
  // world references, beyond an individual lookup inside this call.
  private long[] keys;

  public SurfaceSamples() {
    chunk = null;
    originX = originZ = 0;
    previous = CURRENT.get();
    CURRENT.set(this);
  }

  public SurfaceSamples(ChunkAccess chunk) {
    this.chunk = chunk;
    // BiomeManager's fuzzy lookup can sample one additional quart on each side.
    originX = (chunk.getPos().x << 2) - 1;
    originZ = (chunk.getPos().z << 2) - 1;
    previous = CURRENT.get();
    CURRENT.set(this);
  }

  public static boolean active(ChunkAccess chunk) {
    SurfaceSamples samples = CURRENT.get();
    return samples != null && samples.chunk == chunk;
  }

  public static Climate.TargetPoint sample(
      Climate.Sampler sampler, int x, int y, int z, Operation<Climate.TargetPoint> original) {
    SurfaceSamples samples = CURRENT.get();
    if (samples == null || (samples.owner != null && samples.owner != sampler))
      return original.call(sampler, x, y, z);
    if (samples.chunk == null) {
      if (y < -2048
          || y >= 2048
          || x < -33554432
          || x >= 33554432
          || z < -33554432
          || z >= 33554432) return original.call(sampler, x, y, z);
      if (samples.points == null) {
        samples.owner = sampler;
        Tile tile = ROUGH.get();
        if (tile == null) tile = new Tile(new Climate.TargetPoint[256], new long[256]);
        else ROUGH.set(null); // A nested pass must never reuse a live tile.
        samples.tile = tile;
        samples.points = tile.points;
        samples.keys = tile.keys;
      }
      // One full row plus the preceding row, for either traversal order.
      int i = (x + 65 * z) & 255;
      long key = net.minecraft.core.BlockPos.asLong(x, y, z);
      var saved = samples.points[i];
      if (saved != null && samples.keys[i] == key) return saved;
      var result = original.call(sampler, x, y, z);
      samples.keys[i] = key;
      return samples.points[i] = result;
    }
    int dx = x - samples.originX, dz = z - samples.originZ;
    // These bounds only limit reuse. An outlying point always invokes the actual sampler.
    if (dx < 0 || dx >= 6 || dz < 0 || dz >= 6 || y < -16 || y >= 80)
      return original.call(sampler, x, y, z);
    if (samples.points == null) {
      samples.owner = sampler;
      samples.points = DETAIL.get();
      if (samples.points == null) samples.points = new Climate.TargetPoint[6 * 6 * 96];
      else DETAIL.set(null);
    }
    int slot = (dx * 6 + dz) * 96 + (y + 16);
    Climate.TargetPoint point = samples.points[slot];
    if (point == null) samples.points[slot] = point = original.call(sampler, x, y, z);
    return point;
  }

  @Override
  public void close() {
    if (tile != null) {
      java.util.Arrays.fill(points, null);
      ROUGH.set(tile);
      tile = null;
      points = null;
      keys = null;
    } else if (chunk != null && points != null) {
      java.util.Arrays.fill(points, null);
      DETAIL.set(points);
      points = null;
    }
    if (previous == null) CURRENT.remove();
    else CURRENT.set(previous);
  }
}
