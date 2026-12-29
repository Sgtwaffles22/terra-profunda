package descenthorizons;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Exact climate inputs within a single synchronous surface pass on one DH worker. */
public final class SurfaceSamples implements AutoCloseable {
  private static final ThreadLocal<SurfaceSamples> CURRENT = new ThreadLocal<>();
  private final SurfaceSamples previous;
  private final ChunkAccess chunk;
  private final int originX, originZ;
  private Climate.Sampler owner;
  private Climate.TargetPoint[] points;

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
    int dx = x - samples.originX, dz = z - samples.originZ;
    // These bounds only limit reuse. An outlying point always invokes the actual sampler.
    if (dx < 0 || dx >= 6 || dz < 0 || dz >= 6 || y < -16 || y >= 80)
      return original.call(sampler, x, y, z);
    if (samples.points == null) {
      samples.owner = sampler;
      samples.points = new Climate.TargetPoint[6 * 6 * 96];
    }
    int slot = (dx * 6 + dz) * 96 + (y + 16);
    Climate.TargetPoint point = samples.points[slot];
    if (point == null) samples.points[slot] = point = original.call(sampler, x, y, z);
    return point;
  }

  @Override
  public void close() {
    if (previous == null) CURRENT.remove();
    else CURRENT.set(previous);
  }
}
