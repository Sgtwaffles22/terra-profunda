package terra.mixin;

import terra.VerticalRender;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.SectionOcclusionGraph")
abstract class VerticalGraphMixin {
  // getRelativeFrom has a separate vertical check after vanilla's horizontal distance test.
  @Redirect(
      method = "getRelativeFrom",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/client/renderer/ViewArea;getViewDistance()I"),
      require = 0)
  private int terra$vertical(@Coerce Object area) {
    return ((VerticalRender.View) area).terra$verticalDistance();
  }
}
