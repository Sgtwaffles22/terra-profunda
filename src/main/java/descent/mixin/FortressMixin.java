package descent.mixin;

import descent.NetherComplexes;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NetherFortressStructure.class)
abstract class FortressMixin {
  @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
  private void descent$moveFortress(
      GenerationContext ctx, CallbackInfoReturnable<Optional<GenerationStub>> cir) {
    if (!NetherComplexes.applies(ctx, this, BuiltinStructures.FORTRESS)) return;
    // Vanilla rejects bridge children at negative Y. Assemble the full fortress first.
    cir.setReturnValue(
        cir.getReturnValue()
            .map(
                stub -> {
                  int dy = NetherComplexes.height(ctx) - stub.position().getY();
                  return new GenerationStub(
                      stub.position().offset(0, dy, 0),
                      output -> {
                        var assembled = stub.getPiecesBuilder();
                        assembled.offsetPiecesVertically(dy);
                        assembled.build().pieces().forEach(output::addPiece);
                      });
                }));
  }
}
