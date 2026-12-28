package descent;

import static net.minecraft.world.level.chunk.PalettedContainer.Strategy.SECTION_STATES;

import java.util.Arrays;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;

/**
 * Batch the initial stone pass of an untouched section. The Minecraft 1.21.1 local block palette
 * stores 16 four-bit entries per word, in X, Z, Y order. Only write our own buffer. Once installed,
 * Minecraft owns every further edit.
 */
final class SectionBatch {
  private final BlockState[] states = new BlockState[16];
  private final long[] rows = new long[256];
  private int count = 1;

  SectionBatch() {
    states[0] = Blocks.AIR.defaultBlockState();
  }

  boolean write(int x, int y, int z, BlockState state) {
    int id = 1;
    while (id < count && states[id] != state) id++;
    if (id == count) {
      if (count == states.length || !state.getFluidState().isEmpty() || state.isAir()) return false;
      states[count++] = state;
    }
    int row = (y & 15) * 16 + z;
    int shift = x * 4;
    rows[row] = (rows[row] & ~(15L << shift)) | ((long) id << shift);
    return true;
  }

  // Four consecutive stone blocks in the same section, with a single palette lookup.
  boolean solidRun(int x, int y, int z, BlockState state) {
    int id = 1;
    while (id < count && states[id] != state) id++;
    if (id == count) {
      if (count == states.length || !state.getFluidState().isEmpty() || state.isAir()) return false;
      states[count++] = state;
    }
    int row = (y & 15) * 16 + z;
    long mask = ~(15L << (x * 4)), bits = (long) id << (x * 4);
    for (int i = row; i < row + 64; i += 16) rows[i] = (rows[i] & mask) | bits;
    return true;
  }

  private boolean uniform() {
    if (count != 2) return false;
    for (long row : rows) if (row != 0x1111111111111111L) return false;
    return true;
  }

  void install(LevelChunkSection[] sections, int index) {
    if (count == 1) return;
    var registry = Block.BLOCK_STATE_REGISTRY;
    // A uniform solid section needs no per-block storage.
    var palette =
        uniform()
            ? new PalettedContainer<>(registry, states[1], SECTION_STATES)
            : new PalettedContainer<BlockState>(
                registry,
                SECTION_STATES,
                SECTION_STATES.getConfiguration(registry, 4),
                new SimpleBitStorage(4, 4096, rows),
                Arrays.asList(states).subList(0, count));
    // The normal section constructor rebuilds all ticking and nonempty counts.
    sections[index] = new LevelChunkSection(palette, sections[index].getBiomes());
  }
}
