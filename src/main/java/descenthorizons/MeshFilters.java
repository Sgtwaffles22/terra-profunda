package descenthorizons;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/**
 * DH 3.5 publishes new sets on filter reload. Only memoize membership of a block wrapper
 * in the exact same set while one mesh is being built. Never reuse a visibility decision,
 * which also depends on height, light, the surrounding blocks and the camera.
 */
public final class MeshFilters {
  private static final int WIDTH = 256;
  private final Object[] states = new Object[3 * WIDTH];
  private final boolean[] matches = new boolean[3 * WIDTH];
  private final Object[] filters = new Object[3];
  private final int[] sizes = new int[3];

  public boolean contains(int rule, ObjectOpenHashSet<?> filter, Object state, int paletteId) {
    if (state == null || filter.getClass() != ObjectOpenHashSet.class) return filter.contains(state);
    int base = rule * WIDTH;
    if (filters[rule] != filter || sizes[rule] != filter.size()) {
      if (filters[rule] != null) java.util.Arrays.fill(states, base, base + WIDTH, null);
      filters[rule] = filter;
      sizes[rule] = filter.size();
    }
    // The palette ID is already in a register. A different source, a replaced
    // water state, or another ID with the same low bits must still match by identity.
    int slot = base + (paletteId & (WIDTH - 1));
    if (states[slot] != state) {
      matches[slot] = filter.contains(state);
      states[slot] = state;
    }
    return matches[slot];
  }
}
