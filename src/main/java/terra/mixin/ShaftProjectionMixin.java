package terra.mixin;

import terra.ShaftSight;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.GameRenderer")
abstract class ShaftProjectionMixin {
  @Inject(method = "getDepthFar", at = @At("RETURN"), cancellable = true)
  private void terra$shaftProjection(CallbackInfoReturnable<Float> ci) {
    if (ShaftSight.active && ci.getReturnValueF() < ShaftSight.far())
      ci.setReturnValue(ShaftSight.far());
  }
}
