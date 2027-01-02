package terra.client;

import java.util.*;
import java.util.function.Function;

/** Draft a choice using only entries supplied by the active world creation screen. */
final class WorldChoices<T> {
  enum Family {
    ASCENSION("ascension", "ascension_large"),
    TERRA("hadal", "large_oceans");
    private final String standard, wide;

    Family(String standard, String wide) {
      this.standard = standard;
      this.wide = wide;
    }

    String key(boolean large, boolean integrated) {
      return "terra:" + (large ? wide : standard) + (integrated ? "" : "_vanilla");
    }
  }

  private record Options(Family family, boolean large, boolean integrated) {}

  private static final Map<String, Options> PRESETS = new HashMap<>();

  static {
    for (var family : Family.values())
      for (boolean large : List.of(false, true))
        for (boolean integrated : List.of(true, false))
          PRESETS.put(family.key(large, integrated), new Options(family, large, integrated));
  }

  private static int priority(String key) {
    if ("minecraft:normal".equals(key)) return 0;
    var options = PRESETS.get(key);
    return options == null ? 3 : 1 + options.family.ordinal();
  }

  private final Map<Options, T> variants = new HashMap<>();
  private final List<T> rows = new ArrayList<>();
  private final Map<Integer, Family> groups = new HashMap<>();
  private int selected = -1;
  private boolean large, integrated = true;

  WorldChoices(List<T> entries, T current, Function<T, String> id) {
    // Keep legacy keys readable in saves without presenting duplicate terrain modes.
    entries =
        entries.stream()
            .filter(e -> !Set.of("terra:beyond", "terra:classic").contains(id.apply(e)))
            .sorted(Comparator.comparingInt(e -> priority(id.apply(e))))
            .toList();
    for (T entry : entries) {
      var options = PRESETS.get(id.apply(entry));
      if (options != null) variants.put(options, entry);
    }
    // Group each family independently. A data pack can omit any variant.
    var grouped = new EnumMap<Family, Integer>(Family.class);
    for (var family : Family.values())
      if (PRESETS.values().stream().filter(o -> o.family == family).allMatch(variants::containsKey))
        grouped.put(family, -1);
    for (T entry : entries) {
      var options = PRESETS.get(id.apply(entry));
      if (options != null && grouped.containsKey(options.family)) {
        if (grouped.get(options.family) < 0) {
          grouped.put(options.family, rows.size());
          groups.put(rows.size(), options.family);
          rows.add(entry);
        }
        if (entry.equals(current)) {
          selected = grouped.get(options.family);
          large = options.large;
          integrated = options.integrated;
        }
      } else {
        if (entry.equals(current)) selected = rows.size();
        rows.add(entry);
      }
    }
  }

  int size() {
    return rows.size();
  }

  int selected() {
    return selected;
  }

  Family family(int row) {
    return groups.get(row);
  }

  boolean configurable(int row) {
    return family(row) != null;
  }

  T entry(int row) {
    return rows.get(row);
  }

  void choose(int row) {
    selected = Objects.checkIndex(row, rows.size());
  }

  boolean large() {
    return large;
  }

  boolean integrated() {
    return integrated;
  }

  void large(boolean value) {
    large = value;
  }

  void integrated(boolean value) {
    integrated = value;
  }

  T result() {
    if (selected < 0) return null;
    var family = family(selected);
    return family == null
        ? rows.get(selected)
        : variants.get(new Options(family, large, integrated));
  }

  static final int ROW = 23;

  /** Keep the menu under the World Type button whenever there is room. */
  record Layout(int x, int y, int width, int height, int visible) {
    static Layout at(int screenWidth, int screenHeight, int anchorX, int anchorBottom, int count) {
      int width = Math.min(282, screenWidth - 8);
      // Title, margins, two checkboxes with status lines, and footer.
      int extra = 103;
      int room =
          Math.max(screenHeight - anchorBottom - 6, Math.min(screenHeight - 8, extra + 5 * ROW));
      int visible = Math.min(count, Math.clamp((room - extra) / ROW, 1, 9));
      int height = visible * ROW + extra;
      return new Layout(
          Math.clamp(anchorX, 4, screenWidth - width - 4),
          Math.clamp(anchorBottom + 2, 4, screenHeight - height - 4),
          width,
          height,
          visible);
    }
  }
}
