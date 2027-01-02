package terra.mixin;

import terra.HadalStructures;
import java.util.List;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentPieces;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(OceanMonumentPieces.MonumentBuilding.class)
abstract class MonumentBuildingMixin implements HadalStructures.Monument {
  @Shadow @Final private List<StructurePiece> childPieces;
  @Unique private boolean terra$lowered;

  public boolean terra$placed() {
    return terra$lowered;
  }

  public void terra$place(int base) {
    var outer = (StructurePiece) (Object) this;
    int dy = base - outer.getBoundingBox().minY();
    outer.move(0, dy, 0);
    for (var piece : childPieces) piece.move(0, dy, 0);
    terra$lowered = true;
  }

  // The ocean is already filled. Limit the vanilla clearance pass to the building.
  @ModifyVariable(method = "postProcess", at = @At("STORE"), ordinal = 0)
  private int terra$waterHeight(int height) {
    return terra$lowered ? 25 : height;
  }
}
