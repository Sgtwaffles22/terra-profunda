package terra;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.*;

/** Percentages stored sparsely in the biome source. An absent geology object means 3.5. */
public final class Geology {
  public enum Field {
    TRENCHES,
    SHELF,
    HEIGHT,
    LINKS,
    VERTICAL,
    REGIONS,
    FAULTS,
    BANDS,
    ORES,
    AQUIFERS,
    SEAS,
    RIVERS,
    LAVA_SEAS,
    VAULTS,
    VOLCANISM,
    LANDFORMS,
    INTENSITY
  }

  public static final Geology LEGACY = new Geology(false, Map.of()),
      DEFAULT = new Geology(true, Map.of());
  private final Map<String, Integer> values;
  private final int[] amounts;
  public final boolean enabled;

  private Geology(boolean enabled, Map<String, Integer> values) {
    this.enabled = enabled;
    this.values = Map.copyOf(values);
    amounts = new int[Field.values().length];
    for (var f : Field.values())
      amounts[f.ordinal()] = values.getOrDefault(f.name().toLowerCase(Locale.ROOT), 100);
  }

  public static final Codec<Geology> CODEC =
      Codec.unboundedMap(Codec.STRING, Codec.intRange(0, 200))
          .comapFlatMap(
              m -> {
                // Pre-3.7.1 worlds may contain these retired controls. Never
                // interpret them as a request to modify the surface.
                var active = new HashMap<>(m);
                active
                    .keySet()
                    .removeAll(Set.of("mountains", "ruggedness", "valleys", "islands", "detail"));
                for (String key : active.keySet()) {
                  if (Arrays.stream(Field.values())
                      .noneMatch(f -> f.name().toLowerCase(Locale.ROOT).equals(key)))
                    return DataResult.error(() -> "Unknown geology control " + key);
                }
                return DataResult.success(new Geology(true, active));
              },
              v -> v.values);
  private static final String[] KEYS =
      Arrays.stream(Field.values())
          .map(f -> f.name().toLowerCase(Locale.ROOT))
          .toArray(String[]::new);

  public int get(Field f) {
    return amounts[f.ordinal()];
  }

  public double scale(Field f) {
    return get(f) * .01;
  }

  public Geology with(Field f, int n) {
    if (n < 0 || n > 200) throw new IllegalArgumentException(f.name());
    var map = new HashMap<>(values);
    if (n == 100) map.remove(KEYS[f.ordinal()]);
    else map.put(KEYS[f.ordinal()], n);
    return new Geology(true, map);
  }

  public boolean equals(Object o) {
    return o instanceof Geology g && enabled == g.enabled && values.equals(g.values);
  }

  public int hashCode() {
    return values.hashCode() * 31 + Boolean.hashCode(enabled);
  }
}
