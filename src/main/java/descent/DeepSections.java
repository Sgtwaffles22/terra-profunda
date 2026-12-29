package descent;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.*;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;

/** Read only the live small local palette. Never retain a block array across writes. */
public final class DeepSections {
  public static final boolean ENABLED =
      Boolean.parseBoolean(System.getProperty("descent.serverFastPaths", "true"));

  public interface View {
    BitStorage descent$bits();

    Palette<?> descent$palette();
  }

  public interface Source {
    View descent$current();
  }

  public static final ThreadLocal<Boolean> SAVING = new ThreadLocal<>();
  private static final int[] USED = table();

  private static int[] table() {
    var used = new int[65536];
    for (int i = 0; i < used.length; i++)
      used[i] =
          (1 << (i & 15)) | (1 << ((i >>> 4) & 15)) | (1 << ((i >>> 8) & 15)) | (1 << (i >>> 12));
    return used;
  }

  public static View view(PalettedContainer<?> states) {
    if (states.getClass() != PalettedContainer.class || !(states instanceof Source access))
      return null;
    return access.descent$current();
  }

  // In 1.21.1 the disk and memory layouts agree for 2-16 local block states.
  // Contiguous runs of active entries can be rebased without decoding 4,096 positions.
  // Sparse and wider palettes still use the installed codec.
  public static PalettedContainerRO.PackedData<BlockState> pack(View view) {
    if (view == null) return null;
    var bits = view.descent$bits();
    if (bits.getClass() != SimpleBitStorage.class || bits.getBits() != 4 || bits.getSize() != 4096)
      return null;
    var palette = view.descent$palette();
    int n = palette.getSize();
    if (n < 2 || n > 16) return null;
    var words = bits.getRaw();
    int seen = 0;
    for (long v : words) {
      seen |=
          USED[(int) v & 65535]
              | USED[(int) (v >>> 16) & 65535]
              | USED[(int) (v >>> 32) & 65535]
              | USED[(int) (v >>> 48)];
    }
    if (seen == 0 || seen >= (1 << n)) return null;
    int first = Integer.numberOfTrailingZeros(seen);
    int count = Integer.bitCount(seen);
    if ((seen >>> first) != (1 << count) - 1) return null;
    var entries = new ArrayList<BlockState>(count);
    for (int i = first; i < first + count; i++) entries.add((BlockState) palette.valueFor(i));
    if (count == 1) return new PalettedContainerRO.PackedData<>(entries, Optional.empty());
    // The serializer consumes the stream after release. Never expose the live array.
    long[] copy = words.clone();
    if (first != 0) {
      // Every four-bit index is >= first. No subtraction can borrow across nibbles.
      long offset = 0x1111111111111111L * first;
      for (int i = 0; i < copy.length; ++i) copy[i] -= offset;
    }
    return new PalettedContainerRO.PackedData<>(entries, Optional.of(Arrays.stream(copy)));
  }

  public static BlockState randomState(LevelChunkSection section, int x, int y, int z) {
    if (section.getClass() != LevelChunkSection.class) return section.getBlockState(x, y, z);
    var v = view(section.getStates());
    if (v == null) return section.getBlockState(x, y, z);
    var bits = v.descent$bits();
    if (bits.getClass() != SimpleBitStorage.class || bits.getBits() != 4)
      return section.getBlockState(x, y, z);
    int id = (int) (bits.getRaw()[(y << 4) | z] >>> (x << 2)) & 15;
    return (BlockState) v.descent$palette().valueFor(id);
  }

  // BiomeManager chooses one of eight quart samples around (pos - 2).
  // Bypass its distance calculations only if every candidate shares a palette entry.
  public static Holder<Biome> uniform(ServerLevel level, BlockPos pos) {
    if (!ENABLED || pos.getY() >= -64 || !Depth.supported(level.getMinBuildHeight())) return null;
    int x = pos.getX() - 2, y = pos.getY() - 2, z = pos.getZ() - 2;
    if ((x & 15) >= 12
        || (z & 15) >= 12
        || (y & 15) >= 12
        || y < level.getMinBuildHeight()
        || !Depth.matches(level)) return null;
    var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
    if (chunk == null) return null;
    var section = chunk.getSection(level.getSectionIndex(y));
    if (section.getBiomes() instanceof PalettedContainer<?> biomes) {
      var data = view(biomes);
      if (data != null && data.descent$palette().getSize() == 1)
        return section.getNoiseBiome(0, 0, 0);
    }
    // Old or edited palettes can retain entries no longer in use.
    int u = (x >> 2) & 3, v = (y >> 2) & 3, w = (z >> 2) & 3;
    var first = section.getNoiseBiome(u, v, w);
    for (int i = 1; i < 8; i++)
      if (first != section.getNoiseBiome(u + (i & 1), v + (i >> 2), w + ((i >> 1) & 1)))
        return null;
    return first;
  }

  public interface LightWriter {
    void descent$enableLookups();
  }

  private DeepSections() {}
}
