package terra;

import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicLongArray;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.world.level.biome.Climate;

/** Immutable mountain results and sea-level survey decisions shared between workers.
 * Scoped to a single Ascension and sampler. No chunks or mutable work buffers escape. */
final class SurveyCache {
  private final WeakReference<Climate.Sampler> owner;
  private record Column(int x, int z, Ascension.Profile value) {}
  private final AtomicReferenceArray<Column> columns = new AtomicReferenceArray<>(16384);
  final AtomicLongArray shore = new AtomicLongArray(16384);

  SurveyCache(Climate.Sampler sampler) { owner = new WeakReference<>(sampler); }
  boolean expired() { return owner.refersTo(null); }
  boolean matches(Climate.Sampler sampler) { return owner.refersTo(sampler); }

  // Most biome/height reuse is on the quart grid. Avoid polluting it with the
  // other fifteen columns of a block pass or with neighbouring support probes.
  private static int slot(int x, int z) {
    return ((x >> 2) & 127) | (((z >> 2) & 127) << 7);
  }

  Ascension.Profile get(int x, int z) {
    var entry = columns.get(slot(x, z));
    return entry != null && entry.x == x && entry.z == z ? entry.value : null;
  }

  void put(int x, int z, Ascension.Profile value) {
    columns.set(slot(x, z), new Column(x, z, value));
  }
}
