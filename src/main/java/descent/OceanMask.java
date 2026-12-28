package descent;

import java.util.Arrays;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.LevelChunk;

/** Top-facing occlusion only. The mask never replaces water or a real ocean floor. */
public final class OceanMask {
  public static final int TOP = 62, FADE = TOP - 48, BOTTOM = TOP - 96;
  // Far to near. Each alpha applies to the remaining light, not the original color.
  private static final int[] ALPHA = {255, 158, 100, 64, 40, 24, 12};
  public static final int LAYERS = ALPHA.length;
  // Keep the section containing the opaque face and one more for angled views.
  public static final int KEEP_FROM = (BOTTOM >> 4) - 1;
  public static final OceanMask EMPTY = new OceanMask(new int[16 * LAYERS]);
  public static final OceanMask FULL;

  static {
    int[] rows = new int[16 * LAYERS];
    Arrays.fill(rows, 65535);
    FULL = new OceanMask(rows);
  }

  public static int height(int layer) {
    return BOTTOM + layer * (FADE - BOTTOM) / (LAYERS - 1);
  }

  public static int color(int layer) {
    return (ALPHA[layer] << 24) | 0x061e32;
  }

  private final int[] rows;

  private OceanMask(int[] rows) {
    this.rows = rows;
  }

  public interface Tracker {
    int descent$waterRevision();
  }

  // Track every crossed section, including the surface biome palette. Packet
  // replacement can install a new palette with the same local revision number.
  public static long revision(LevelChunk chunk, long tick) {
    int first = chunk.getSectionIndex(TOP), last = chunk.getSectionIndex(BOTTOM);
    long stamp = 1;
    for (int i = first + 1; i >= last; i--) {
      Object palette =
          i > first ? chunk.getSection(first).getBiomes() : chunk.getSection(i).getStates();
      if (!(palette instanceof Tracker t)) return tick / 40;
      stamp = (stamp ^ System.identityHashCode(palette)) * 1099511628211L;
      stamp = (stamp ^ t.descent$waterRevision()) * 1099511628211L;
    }
    return stamp;
  }

  public interface Sample {
    boolean ocean(int x, int z);

    boolean water(int x, int y, int z);

    default boolean allWater(int sectionY) {
      return false;
    }
  }

  public interface Faces {
    void quad(int x, int z, int endX, int endZ);
  }

  public static boolean above(double y, boolean air) {
    return air && y >= TOP + 8.0 / 9;
  }

  public static OceanMask scan(LevelChunk chunk) {
    var upper = chunk.getSection(chunk.getSectionIndex(TOP));
    if (upper.hasOnlyAir()) return EMPTY;
    return sample(
        new Sample() {
          public boolean ocean(int x, int z) {
            return upper.getNoiseBiome(x >> 2, 3, z >> 2).is(BiomeTags.IS_OCEAN);
          }

          public boolean water(int x, int y, int z) {
            return chunk
                .getSection(chunk.getSectionIndex(y))
                .getFluidState(x, y & 15, z)
                .is(FluidTags.WATER);
          }

          public boolean allWater(int sectionY) {
            var section = chunk.getSection(chunk.getSectionIndex(sectionY << 4));
            return !section.getStates().maybeHas(s -> !s.getFluidState().is(FluidTags.WATER));
          }
        });
  }

  public static OceanMask sample(Sample s) {
    // Start with one bit per ocean column. A gap permanently clears that bit
    // for all deeper layers. A uniform water section costs one palette check.
    int[] wet = null;
    for (int v = 0; v < 16; v += 4)
      for (int u = 0; u < 16; u += 4) {
        if (!s.ocean(u, v)) continue;
        if (wet == null) wet = new int[16];
        for (int z = v; z < v + 4; z++) wet[z] |= 15 << u;
      }
    if (wet == null) return EMPTY;
    int[] rows = null;
    int layer = LAYERS - 1;
    for (int y = TOP; y >= BOTTOM; ) {
      boolean uniform = s.allWater(y >> 4);
      int end = Math.max(BOTTOM, y & ~15);
      for (; y >= end; y--) {
        if (!uniform) {
          int any = 0;
          for (int z = 0; z < 16; z++) {
            for (int bits = wet[z]; bits != 0; bits &= bits - 1) {
              int x = Integer.numberOfTrailingZeros(bits);
              if (!s.water(x, y, z)) wet[z] &= ~(1 << x);
            }
            any |= wet[z];
          }
          if (any == 0) return rows == null ? EMPTY : new OceanMask(rows);
        }
        if (y != height(layer)) continue;
        if (rows == null) rows = new int[16 * LAYERS];
        System.arraycopy(wet, 0, rows, 16 * layer--, 16);
      }
    }
    for (int row : wet) if (row != 65535) return new OceanMask(rows);
    return FULL;
  }

  public boolean same(OceanMask other) {
    return this == other || Arrays.equals(rows, other.rows);
  }

  // Merge identical adjacent scan lines, then emit each contiguous run once.
  public void emit(int layer, int x0, int z0, Faces out) {
    if (this == FULL) {
      out.quad(x0, z0, x0 + 16, z0 + 16);
      return;
    }
    int offset = 16 * layer;
    for (int z = 0; z < 16; ) {
      int mask = rows[offset + z], end = z + 1;
      while (end < 16 && rows[offset + end] == mask) end++;
      while (mask != 0) {
        int x = Integer.numberOfTrailingZeros(mask);
        int u = x + Integer.numberOfTrailingZeros(~(mask >>> x));
        out.quad(x0 + x, z0 + z, x0 + u, z0 + end);
        mask &= -1 << u;
      }
      z = end;
    }
  }
}
