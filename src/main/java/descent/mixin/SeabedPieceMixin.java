package descent.mixin;

import descent.HadalStructures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.structures.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({
  ShipwreckPieces.ShipwreckPiece.class,
  OceanRuinPieces.OceanRuinPiece.class,
  RuinedPortalPiece.class
})
abstract class SeabedPieceMixin extends TemplateStructurePiece
    implements HadalStructures.SeabedPiece {
  private SeabedPieceMixin(
      StructurePieceType type, CompoundTag tag, StructureTemplateManager templates) {
    super(type, tag, templates, id -> null);
  }

  @Unique private boolean descent$fixed;

  public boolean descent$anchored() {
    return descent$fixed;
  }

  public void descent$anchor(int y) {
    // Oversized wrecks may already have had their origin shifted without their bounds.
    templatePosition = templatePosition.atY(y);
    boundingBox = template.getBoundingBox(placeSettings, templatePosition);
    descent$fixed = true;
  }

  // Vanilla otherwise re-samples a partially decorated heightmap for each chunk.
  // Keep the template processors, chest markers, archaeology and drowned handling.
  @Inject(method = "postProcess", at = @At("HEAD"), cancellable = true)
  private void descent$stable(
      WorldGenLevel level,
      StructureManager structures,
      ChunkGenerator gen,
      RandomSource random,
      BoundingBox clip,
      ChunkPos chunk,
      BlockPos pivot,
      CallbackInfo ci) {
    // Ocean portals already use the stored template position. Retain
    // their native processors, loot and surrounding netherrack features.
    if (!descent$fixed || (Object) this instanceof RuinedPortalPiece) return;
    super.postProcess(level, structures, gen, random, clip, chunk, pivot);
    ci.cancel();
  }
}
