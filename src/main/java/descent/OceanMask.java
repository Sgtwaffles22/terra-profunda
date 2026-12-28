package descent;

import java.util.Arrays;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.LevelChunk;

/** Top-facing occlusion only. The mask never replaces water or a real ocean floor. */
public final class OceanMask {
  public static final int TOP = 62, BOTTOM = 32;
  public static final OceanMask EMPTY = new OceanMask(new int[16]);
  public static final OceanMask FULL;

  static {
    int[] rows = new int[16];
    Arrays.fill(rows, 65535);
    FULL = new OceanMask(rows);
  }

  private final int[] rows;

  private OceanMask(int[] rows) {
    this.rows = rows;
  }

  // Only observed palettes need to count changes. Both block updates and
  // replacement chunk packets pass through PaletteSnapshotMixin.
  public interface Tracker {
    int descent$waterRevision();
  }

  public static long revision(LevelChunk chunk, long tick) {
    var upper = chunk.getSection(chunk.getSectionIndex(TOP)).getStates();
    var lower = chunk.getSection(chunk.getSectionIndex(BOTTOM)).getStates();
    if (upper instanceof Tracker a && lower instanceof Tracker b)
      return ((long) a.descent$waterRevision() << 32)
          | Integer.toUnsignedLong(b.descent$waterRevision());
    return tick / 40;
  }

  public interface Sample {
    boolean ocean(int x, int z);

    boolean water(int x, int y, int z);
  }

  public interface Faces {
    void quad(int x, int z, int endX, int endZ);
  }

  public static boolean above(double y, boolean air) {
    return air && y >= TOP + 8.0 / 9;
  }

  public static OceanMask scan(LevelChunk chunk) {
    var upper = chunk.getSection(chunk.getSectionIndex(TOP));
    var lower = chunk.getSection(chunk.getSectionIndex(BOTTOM));
    if (upper.hasOnlyAir() || lower.hasOnlyAir()) return EMPTY;
    return sample(
        new Sample() {
          public boolean ocean(int x, int z) {
            return upper.getNoiseBiome(x >> 2, 3, z >> 2).is(BiomeTags.IS_OCEAN);
          }

          public boolean water(int x, int y, int z) {
            return (y >= 48 ? upper : lower).getFluidState(x, y & 15, z).is(FluidTags.WATER);
          }
        });
  }

  public static OceanMask sample(Sample s) {
    int[] rows = null;
    int count = 0;
    for (int v = 0; v < 16; v += 4)
      for (int u = 0; u < 16; u += 4) {
        if (!s.ocean(u, v)) continue;
        for (int z = v; z < v + 4; z++)
          for (int x = u; x < u + 4; x++) {
            if (!s.water(x, TOP, z) || !s.water(x, BOTTOM, z)) continue;
            int y = TOP - 1;
            while (y > BOTTOM && s.water(x, y, z)) y--;
            if (y != BOTTOM) continue;
            if (rows == null) rows = new int[16];
            rows[z] |= 1 << x;
            count++;
          }
      }
    return count == 0 ? EMPTY : count == 256 ? FULL : new OceanMask(rows);
  }

  public boolean same(OceanMask other) {
    return this == other || Arrays.equals(rows, other.rows);
  }

  // Merge identical adjacent scan lines, then emit each contiguous run once.
  public void emit(int x0, int z0, Faces out) {
    for (int z = 0; z < 16; ) {
      int mask = rows[z], end = z + 1;
      while (end < 16 && rows[end] == mask) end++;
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
