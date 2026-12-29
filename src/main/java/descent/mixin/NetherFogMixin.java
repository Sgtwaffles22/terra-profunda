package descent.mixin;

import descent.NetherView;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.DimensionSpecialEffects$OverworldEffects")
abstract class NetherFogMixin {
  // Use the renderer's native thick fog path. Its fluid and status effect overrides still apply.
  @Inject(method = "isFoggyAt", at = @At("HEAD"), cancellable = true)
  private void descent$fog(int x, int z, CallbackInfoReturnable<Boolean> ci) {
    if (NetherView.active() || NetherView.cavern()) ci.setReturnValue(true);
  }

  @Inject(method = "getBrightnessDependentFogColor", at = @At("HEAD"), cancellable = true)
  private void descent$color(Vec3 color, float day, CallbackInfoReturnable<Vec3> ci) {
    if (NetherView.active()) ci.setReturnValue(color);
  }
}
