package terra;

import java.lang.ref.WeakReference;
import net.minecraft.world.level.levelgen.*;

/** Full-world height queries only. Never share clipped, synthetic or mutable columns. */
public final class ValleyHeights {
  public static final int MISS = Integer.MIN_VALUE;
  private static final ThreadLocal<ValleyHeights> LOCAL = new ThreadLocal<>();
  private final WeakReference<RandomState> state;
  private final WeakReference<NoiseBasedChunkGenerator> generator;
  private final long[] keys = new long[4096];
  private final short[] surface = new short[4096], bed = new short[4096];
  RiverPassage.Plans passages;
  private final byte[] water = new byte[4096];

  private ValleyHeights(NoiseBasedChunkGenerator gen, RandomState random) {
    state = new WeakReference<>(random);
    generator = new WeakReference<>(gen);
    java.util.Arrays.fill(keys, Long.MIN_VALUE);
  }

  public static ValleyHeights forWorker(NoiseBasedChunkGenerator gen, RandomState random) {
    var result = LOCAL.get();
    if (result == null || !result.state.refersTo(random) || !result.generator.refersTo(gen))
      LOCAL.set(result = new ValleyHeights(gen, random));
    return result;
  }

  private int slot(int x, int z) {
    int i = (x & 63) | ((z & 63) << 6);
    long key = net.minecraft.world.level.ChunkPos.asLong(x, z);
    if (keys[i] != key) {
      keys[i] = key;
      surface[i] = bed[i] = 0;
      water[i] = 0;
    }
    return i;
  }

  private short[] table(Heightmap.Types type) {
    if (type == Heightmap.Types.WORLD_SURFACE_WG) return surface;
    if (type == Heightmap.Types.OCEAN_FLOOR_WG) return bed;
    return null;
  }

  public int get(int x, int z, Heightmap.Types type) {
    short[] t = table(type);
    if (t == null) return MISS;
    int value = t[slot(x, z)];
    return value == 0 ? MISS : value - 2048;
  }

  public void put(int x, int z, Heightmap.Types type, int y) {
    short[] t = table(type);
    if (t != null && y > -2048 && y <= 2032) t[slot(x, z)] = (short) (y + 2048);
  }

  int water(int x, int z) {
    return water[slot(x, z)];
  }

  void water(int x, int z, boolean open) {
    water[slot(x, z)] = (byte) (open ? 1 : -1);
  }
}
