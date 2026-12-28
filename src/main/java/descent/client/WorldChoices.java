package descent.client;

import java.util.*;
import java.util.function.Function;

/** Draft a choice using only entries supplied by the active world creation screen. */
final class WorldChoices<T> {
  private record Options(boolean large, boolean integrated) {}

  private static final Map<String, Options> PRESETS =
      Map.of(
          "descent:hadal", new Options(false, true),
          "descent:hadal_vanilla", new Options(false, false),
          "descent:large_oceans", new Options(true, true),
          "descent:large_oceans_vanilla", new Options(true, false));

  private static int priority(String key) {
    if ("minecraft:normal".equals(key)) return 0;
    if (PRESETS.containsKey(key)) return 1;
    return "descent:long_descent".equals(key) ? 2 : 3;
  }

  private final Map<Options, T> variants = new HashMap<>();
  private final List<T> rows = new ArrayList<>();
  private int hadal = -1;
  private int selected = -1;
  private Options draft = new Options(false, true);

  WorldChoices(List<T> entries, T current, Function<T, String> id) {
    // Work on a copy. The extended list and data packs may still include
    // the legacy key even though it is no longer in the normal preset tag.
    entries =
        entries.stream()
            .filter(e -> !"descent:beyond".equals(id.apply(e)))
            .sorted(Comparator.comparingInt(e -> priority(id.apply(e))))
            .toList();
    for (T entry : entries) {
      var options = PRESETS.get(id.apply(entry));
      if (options != null) variants.put(options, entry);
    }
    // Data packs can replace the normal preset tag. Never synthesize a
    // combination which the pack deliberately left out.
    boolean group = variants.size() == PRESETS.size();
    for (T entry : entries) {
      var options = PRESETS.get(id.apply(entry));
      if (group && options != null) {
        if (hadal < 0) {
          hadal = rows.size();
          rows.add(entry);
        }
        if (entry.equals(current)) {
          selected = hadal;
          draft = options;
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

  boolean hadal(int row) {
    return row >= 0 && row == hadal;
  }

  T entry(int row) {
    return rows.get(row);
  }

  void choose(int row) {
    selected = Objects.checkIndex(row, rows.size());
  }

  boolean large() {
    return draft.large;
  }

  boolean integrated() {
    return draft.integrated;
  }

  void large(boolean value) {
    draft = new Options(value, draft.integrated);
  }

  void integrated(boolean value) {
    draft = new Options(draft.large, value);
  }

  T result() {
    if (selected < 0) return null;
    return hadal(selected) ? variants.get(draft) : rows.get(selected);
  }

  /** Keep the menu under the World Type button whenever there is room. */
  record Layout(int x, int y, int width, int height, int visible) {
    static Layout at(int screenWidth, int screenHeight, int anchorX, int anchorBottom, int count) {
      int width = Math.min(282, screenWidth - 8);
      // Title, margins, two checkboxes with status lines, and footer.
      int extra = 114;
      int room =
          Math.max(screenHeight - anchorBottom - 6, Math.min(screenHeight - 8, extra + 4 * 20));
      int visible = Math.min(count, Math.clamp((room - extra) / 20, 1, 9));
      int height = visible * 20 + extra;
      return new Layout(
          Math.clamp(anchorX, 4, screenWidth - width - 4),
          Math.clamp(anchorBottom + 2, 4, screenHeight - height - 4),
          width,
          height,
          visible);
    }
  }
}
