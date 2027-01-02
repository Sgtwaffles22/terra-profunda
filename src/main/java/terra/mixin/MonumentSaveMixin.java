package terra.mixin;

import terra.HadalStructures;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(StructureStart.class)
abstract class MonumentSaveMixin {
  // Vanilla regenerates the hidden child rooms from the structure seed at Y 39 on load.
  @Inject(method = "createTag", at = @At("RETURN"))
  private void terra$save(
      StructurePieceSerializationContext context,
      ChunkPos chunk,
      CallbackInfoReturnable<CompoundTag> result) {
    var start = (StructureStart) (Object) this;
    if (start.isValid()
        && start.getPieces().getFirst() instanceof HadalStructures.SeabedPiece piece
        && piece.terra$anchored()) result.getReturnValue().putBoolean("terra:seabed", true);
    if (start.isValid()
        && start.getPieces().getFirst() instanceof HadalStructures.Monument m
        && m.terra$placed())
      result
          .getReturnValue()
          .putInt("terra:monument_base", start.getPieces().getFirst().getBoundingBox().minY());
  }

  @Inject(method = "loadStaticStart", at = @At("RETURN"))
  private static void terra$restore(
      StructurePieceSerializationContext context,
      CompoundTag tag,
      long seed,
      CallbackInfoReturnable<StructureStart> result) {
    var start = result.getReturnValue();
    if (tag.getBoolean("terra:seabed") && start != null && start.isValid()) {
      for (var piece : start.getPieces())
        if (piece instanceof HadalStructures.SeabedPiece sea)
          sea.terra$anchor(piece.getBoundingBox().minY());
    }
    if (tag.contains("terra:monument_base", 3)
        && start != null
        && start.isValid()
        && start.getPieces().getFirst() instanceof HadalStructures.Monument m)
      m.terra$place(tag.getInt("terra:monument_base"));
  }
}
