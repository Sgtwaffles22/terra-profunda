package descenthorizons.mixin;

import com.seibel.distanthorizons.common.commonMixins.MixinVanillaFogCommon_neoforge;
import descent.NetherView;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** DH 3.5 can disable vanilla fog after NeoForge has set the cave fade, even
 * when both distant terrain passes were cancelled. Keep the current frame's
 * fog distances without changing DH's settings or its surface behaviour. */
@Mixin(value = MixinVanillaFogCommon_neoforge.class, remap = false)
abstract class CavernFogMixin {
  @Inject(method = "cancelFog", at = @At("HEAD"), cancellable = true)
  private static void descentHorizons$keepCaveFog(
      Camera camera, FogRenderer.FogMode mode, CallbackInfoReturnable<Boolean> result) {
    if (mode == FogRenderer.FogMode.FOG_TERRAIN && NetherView.cavern())
      result.setReturnValue(false);
  }
}
