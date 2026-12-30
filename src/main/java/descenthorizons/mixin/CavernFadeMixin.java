package descenthorizons.mixin;

import com.seibel.distanthorizons.core.api.internal.ClientApi;
import descent.NetherView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DH blends an earlier LOD color buffer onto distant Minecraft geometry
 * even when this frame's LOD render was cancelled. Both fade passes share
 * this entry point. Leave the current frame's black cave fog intact. */
@Mixin(value = ClientApi.class, remap = false)
abstract class CavernFadeMixin {
  @Inject(method = "renderFadePass", at = @At("HEAD"), cancellable = true)
  private void descentHorizons$skipCaveBlend(CallbackInfo ci) {
    if (NetherView.cavern()) ci.cancel();
  }
}
