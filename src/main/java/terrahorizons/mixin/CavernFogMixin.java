package terrahorizons.mixin;

import com.seibel.distanthorizons.common.commonMixins.MixinVanillaFogCommon_neoforge;
import terra.NetherView;
import terra.client.AlpineWeather;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keep NeoForge's terrain fade for caves and active whiteouts only.
 * DH normally clears it at the end of FogRenderer.setupFog. */
@Mixin(value = MixinVanillaFogCommon_neoforge.class, remap = false)
abstract class CavernFogMixin {
  @Inject(method = "cancelFog", at = @At("HEAD"), cancellable = true)
  private static void terraHorizons$keepTerrainFog(
      Camera camera, FogRenderer.FogMode mode, CallbackInfoReturnable<Boolean> result) {
    if (mode == FogRenderer.FogMode.FOG_TERRAIN
        && (NetherView.cavern() || AlpineWeather.stormFog() > 0))
      result.setReturnValue(false);
  }
}
