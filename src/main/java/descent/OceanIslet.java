package descent;

import it.unimi.dsi.fastutil.longs.*;
import java.lang.ref.WeakReference;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.*;

/**
 * Decide from the seeded waterline, including adjoining chunks, before decoration. No neighbour
 * reads, so scratch terrain and playable chunks agree in any generation order.
 */
public final class OceanIslet {
  private static final int WATERLINE = 62, MAX_TOP = 69, MAX_AREA = 160;
  // The whole rim must fall at least this far from the waterline (Y -192 or deeper).
  // Use the shallowest possible dry edge, so the decision is independent of the starting block.
  private static final int MIN_DROP = 254;
  private static final LevelHeightAccessor SLICE = LevelHeightAccessor.create(48, 32);
  private static final ThreadLocal<OceanIslet> LOCAL = ThreadLocal.withInitial(OceanIslet::new);
  private WeakReference<RandomState> seed = new WeakReference<>(null);
  private WeakReference<NoiseBasedChunkGenerator> owner = new WeakReference<>(null);
  private final Long2BooleanOpenHashMap answers = new Long2BooleanOpenHashMap();
  private final LongOpenHashSet seen = new LongOpenHashSet();
  private final long[] land = new long[MAX_AREA];
  private int size;

  private OceanIslet() {}

  public static boolean remove(
      NoiseBasedChunkGenerator generator,
      RandomState random,
      Strata source,
      int x,
      int z,
      int top,
      int bed) {
    if (!source.flatOceans
        || top < WATERLINE
        || top > MAX_TOP
        || WATERLINE - bed < MIN_DROP
        || generator.getSeaLevel() != WATERLINE + 1
        || generator.getBiomeSource() != source) return false;
    var cache = LOCAL.get();
    if (!cache.seed.refersTo(random)
        || !cache.owner.refersTo(generator)
        || cache.answers.size() >= 4096) {
      cache.seed = new WeakReference<>(random);
      cache.owner = new WeakReference<>(generator);
      cache.answers.clear();
    }
    long key = ChunkPos.asLong(x, z);
    if (cache.answers.containsKey(key)) return cache.answers.get(key);
    boolean tiny = cache.survey(generator, random, source, x, z);
    for (int i = 0; i < cache.size; i++) cache.answers.put(cache.land[i], tiny);
    return tiny;
  }

  // Query just the sea-level slice of native terrain. Include diagonal links so
  // a narrow peninsula can't be cut off. Reject the whole patch on any uncertainty.
  private boolean survey(
      NoiseBasedChunkGenerator generator, RandomState random, Strata source, int x, int z) {
    seen.clear();
    size = 0;
    int nativeTop = top(generator, random, x, z);
    if (nativeTop < WATERLINE || nativeTop > MAX_TOP) return false;
    land[size++] = ChunkPos.asLong(x, z);
    seen.add(land[0]);
    var climate = random.sampler();
    for (int i = 0; i < size; i++) {
      int u = ChunkPos.getX(land[i]), v = ChunkPos.getZ(land[i]);
      for (int a = u - 1; a <= u + 1; a++)
        for (int b = v - 1; b <= v + 1; b++) {
          long p = ChunkPos.asLong(a, b);
          if (!seen.add(p)) continue;
          if (WATERLINE - HadalOcean.seabed(climate, a, b, source) < MIN_DROP
              || !source.getNoiseBiome(a >> 2, 15, b >> 2, climate).is(BiomeTags.IS_OCEAN))
            return false;
          int h = top(generator, random, a, b);
          if (h < WATERLINE) continue;
          // Bound the work by connected area, not the bounding box. A narrow
          // islet may cross several chunks yet expose a very small grass cap.
          if (h > MAX_TOP || size == MAX_AREA) return false;
          land[size++] = p;
        }
    }
    return true;
  }

  private static int top(NoiseBasedChunkGenerator generator, RandomState random, int x, int z) {
    return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, SLICE, random) - 1;
  }
}
