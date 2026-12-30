package descent.mixin;

import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.LightTexture")
abstract class NetherLightMixin {
  // Keep the real dimension's brightness curve for both sky and block light.
  // Applying Nether ambient light here brightens every unlit texel on entry.
  // One final ABGR value per lightmap texel. x is block light and y is sky light.
  @ModifyArg(
      method = "updateLightTexture",
      at = @At(value = "INVOKE",
          target = "Lcom/mojang/blaze3d/platform/NativeImage;setPixelRGBA(III)V"),
      index = 2,
      require = 0)
  private int descent$dive(int block, int sky, int abgr) {
    return descent.client.DiveLight.pixel(block, abgr);
  }
}
