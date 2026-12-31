package descent;

import java.util.IdentityHashMap;
import net.minecraft.nbt.*;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.util.ZeroBitStorage;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;

/** Reuse the vanilla encoding of repeated states only within one ChunkSerializer.write. */
public final class SectionEncoder {
  private final IdentityHashMap<BlockState, CompoundTag> encoded = new IdentityHashMap<>();

  public CompoundTag encode(PalettedContainer<?> states) {
    if (states.getClass() != PalettedContainer.class) return null;
    PalettedContainerRO.PackedData<BlockState> snapshot;
    states.acquire();
    try {
      var view = DeepSections.view(states);
      if (view == null) return null;
      var bits = view.descent$bits();
      if (bits.getClass() == ZeroBitStorage.class
          && bits.getSize() == 4096
          && view.descent$palette().getSize() == 1
          && view.descent$palette().valueFor(0) instanceof BlockState state) {
        snapshot =
            new PalettedContainerRO.PackedData<>(
                java.util.List.of(state), java.util.Optional.empty());
      } else {
        if (bits.getClass() != SimpleBitStorage.class || bits.getBits() != 4) return null;
        snapshot = DeepSections.pack(view);
      }
    } finally {
      states.release();
    }
    if (snapshot == null) return null;

    // The 1.21.1 disk layout for these palettes is zero or four bits per entry.
    // Keep the stored arrays independent, even for equal states in adjacent sections.
    var palette = new ListTag();
    for (BlockState state : snapshot.paletteEntries()) {
      var entry = encoded.get(state);
      if (entry == null) {
        var result = BlockState.CODEC.encodeStart(NbtOps.INSTANCE, state);
        if (!(result.result().orElse(null) instanceof CompoundTag tag)) return null;
        encoded.put(state, tag);
        entry = tag;
      }
      palette.add(entry.copy());
    }
    var tag = new CompoundTag();
    tag.put("palette", palette);
    snapshot.storage().ifPresent(words -> tag.putLongArray("data", words.toArray()));
    return tag;
  }
}
