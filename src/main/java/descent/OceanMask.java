package descent;

import java.util.Arrays;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Top-facing occlusion only. The mask never replaces water or a real ocean floor. */
public final class OceanMask {
  public static final int TOP = 62, FADE = TOP - 48, BOTTOM = TOP - 96;
  public static final int LAYERS = 10;

  public record Visibility(int depth, int darkness) {
    public static final Visibility DEFAULT = new Visibility(96, 100);

    public Visibility {
      if (depth < 48 || depth > 160 || darkness < 25 || darkness > 150)
        throw new IllegalArgumentException("Ocean visibility");
    }

    public int bottom() {
      return TOP - depth;
    }

    public int keep() {
      return (bottom() >> 4) - 1;
    }

    public int y(int layer) {
      return bottom() + Math.round(layer * depth / (2f * (LAYERS - 1)));
    }

    // Each interval removes a fraction of the light left at the preceding depth.
    // Opacity rises slowly near the shelf and approaches one toward the floor.
    public int colorAt(int layer) {
      if (layer == 0) return 0xff061e32;
      double t = (LAYERS - layer) / (double) LAYERS;
      int alpha =
          Math.clamp(
              (int) Math.round(255 * (1 - Math.exp(-.185 * t / (1 - t) * darkness / 100))), 1, 254);
      return alpha << 24 | 0x061e32;
    }

    public float strength(double cameraY, float pitch) {
      double t = Math.clamp((cameraY - 59) / 4, 0, 1);
      double air = Math.clamp((cameraY - 63) / depth, 0, 1);
      double angle = Math.clamp((80 - pitch) / 80, 0, 1);
      return (float) (t * t * (3 - 2 * t) * (1 + .24 * air + .16 * angle));
    }
  }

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
    return Visibility.DEFAULT.y(layer);
  }

  public static int color(int layer) {
    return Visibility.DEFAULT.colorAt(layer);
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
  public static long revision(LevelChunk chunk, long tick, Visibility view) {
    int first = chunk.getSectionIndex(TOP), last = chunk.getSectionIndex(view.bottom());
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

    // A floating cap can hide water directly below it without blocking an angled view.
    default boolean iceberg(int x, int y, int z) {
      return false;
    }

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
    return scan(chunk, Visibility.DEFAULT);
  }

  public static OceanMask scan(LevelChunk chunk, Visibility view) {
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

          private BlockState state(int x, int y, int z) {
            return chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x, y & 15, z);
          }

          public boolean iceberg(int x, int y, int z) {
            var block = state(x, y, z);
            if (block.is(BlockTags.ICE) || block.is(Blocks.FROSTED_ICE)) return true;
            // A magma pocket can interrupt an iceberg. Never bridge a bare vent or floor.
            if (!block.is(Blocks.MAGMA_BLOCK)) return false;
            for (int dy = 1; dy <= 2; ++dy) {
              if (y + dy <= TOP && state(x, y + dy, z).is(BlockTags.ICE)) return true;
              if (y >= dy && state(x, y - dy, z).is(BlockTags.ICE)) return true;
            }
            return false;
          }

          public boolean allWater(int sectionY) {
            var section = chunk.getSection(chunk.getSectionIndex(sectionY << 4));
            return !section.getStates().maybeHas(s -> !s.getFluidState().is(FluidTags.WATER));
          }
        },
        view);
  }

  public static OceanMask sample(Sample s) {
    return sample(s, Visibility.DEFAULT);
  }

  public static OceanMask sample(Sample s, Visibility view) {
    // Each bit tracks a column that can still have open water below it. A dry gap
    // or the seabed stops it permanently. Ice only interrupts the faces it occupies.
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
    boolean hasIce = false;
    for (int y = TOP; y >= view.bottom(); ) {
      boolean uniform = s.allWater(y >> 4);
      int end = Math.max(view.bottom(), y & ~15);
      for (; y >= end; y--) {
        boolean emit = y == view.y(layer);
        if (emit && rows == null) rows = new int[16 * LAYERS];
        if (uniform) {
          if (emit) System.arraycopy(wet, 0, rows, 16 * layer, 16);
        } else {
          int any = 0;
          for (int z = 0; z < 16; z++) {
            int ice = 0;
            for (int bits = wet[z]; bits != 0; bits &= bits - 1) {
              int x = Integer.numberOfTrailingZeros(bits);
              if (s.water(x, y, z)) continue;
              if (y >= 0 && s.iceberg(x, y, z)) {
                ice |= 1 << x;
                hasIce = true;
              } else wet[z] &= ~(1 << x);
            }
            if (emit) rows[16 * layer + z] = wet[z] & ~ice;
            any |= wet[z];
          }
          if (any == 0) return rows == null ? EMPTY : new OceanMask(rows);
        }
        if (emit) --layer;
      }
    }
    // FULL also authorizes section culling. Even a fully backed iceberg needs
    // native geometry, including when it freezes or thaws between scans.
    if (hasIce) return new OceanMask(rows);
    for (int row : wet) if (row != 65535) return new OceanMask(rows);
    return FULL;
  }

  public boolean same(OceanMask other) {
    return this == other || (this != FULL && other != FULL && Arrays.equals(rows, other.rows));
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
