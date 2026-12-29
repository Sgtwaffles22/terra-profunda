package descent.mixin;

import descent.NetherView;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.LightTexture")
abstract class NetherLightMixin {
  @ModifyArg(
      method = "updateLightTexture",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/LightTexture;getBrightness(Lnet/minecraft/world/level/dimension/DimensionType;I)F"),
      index = 0,
      require = 0)
  private DimensionType descent$brightness(DimensionType actual) {
    return NetherView.light(actual);
  }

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
