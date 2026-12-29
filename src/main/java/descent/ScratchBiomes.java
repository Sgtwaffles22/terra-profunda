package descent;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkAccess;

/** One synchronous DH biome fill. Keep only exact cave picks for overlapping request borders. */
public final class ScratchBiomes implements BiomeResolver {
  private record Picks(long pos, long salt, BiomeBridge.Pool pool, Holder<Biome>[] values) {}

  static final class Cache {
    // 8 by 8 chunks. At most 64 * 492 * 16 references, about 2 MiB with compressed oops.
    private final AtomicReferenceArray<Picks> slots = new AtomicReferenceArray<>(64);
  }

  private final Strata source;
  private final Climate.Sampler sampler;
  private final int cx, cz, slot, low;
  private final NetherTerrain terrain;
  private final NetherTerrain.Scratch nether;
  private final Picks picks;
  private final boolean hit;

  @SuppressWarnings("unchecked")
  public ScratchBiomes(Strata source, ChunkAccess chunk, Climate.Sampler sampler) {
    this.source = source;
    this.sampler = sampler;
    ChunkPos pos = chunk.getPos();
    cx = pos.x;
    cz = pos.z;
    slot = (cx & 7) | ((cz & 7) << 3);
    low = source.integrated ? (source.top() >> 2) + 1 : Depth.BEYOND >> 2;
    terrain = source.integrated ? source.netherTerrain() : null;
    nether = terrain == null ? null : terrain.new Scratch();
    long salt = Strata.climateSalt(sampler);
    var current = source.scratchBiomes.slots.get(slot);
    var pool = source.caves;
    hit =
        current != null
            && current.pos == pos.toLong()
            && current.salt == salt
            && current.pool == pool;
    picks =
        hit
            ? current
            : new Picks(
                pos.toLong(), salt, pool, (Holder<Biome>[]) new Holder<?>[(-16 - low) * 16]);
  }

  @Override
  public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler climate) {
    if (y >= -16 || (x >> 2) != cx || (z >> 2) != cz || climate != sampler)
      return source.getNoiseBiome(x, y, z, climate);
    if (y < low)
      return nether != null && source.netherTerrain() == terrain
          ? nether.biome(x, y, z)
          : source.getNoiseBiome(x, y, z, climate);
    int i = ((y - low) << 4) | ((z & 3) << 2) | (x & 3);
    if (hit) {
      var saved = picks.values[i];
      if (saved != null && source.caves == picks.pool) return saved;
      return source.getNoiseBiome(x, y, z, climate);
    }
    return picks.values[i] = source.getNoiseBiome(x, y, z, climate);
  }

  /** Publish only after a successful fill. Readers never mutate a shared array. */
  public void finish() {
    if (!hit && source.caves == picks.pool) source.scratchBiomes.slots.set(slot, picks);
  }
}
