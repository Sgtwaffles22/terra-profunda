package descent.mixin;

import descent.ShaftSight;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Sodium 0.8.15 tests horizontal distance separately from signed vertical displacement. */
@Pseudo
@Mixin(
    targets = "net.caffeinemc.mods.sodium.client.render.chunk.occlusion.OcclusionCuller",
    remap = false)
abstract class SodiumDepthMixin {
  @ModifyArg(
      method = "isWithinRenderDistance",
      at = @At(value = "INVOKE", target = "Ljava/lang/Math;abs(F)F"),
      index = 0,
      require = 0)
  private static float descent$shaftDepth(float deltaY) {
    return ShaftSight.active && deltaY < 0 ? 0 : deltaY;
  }
}
