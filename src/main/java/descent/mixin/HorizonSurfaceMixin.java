package descent.mixin;

import descent.HorizonSurface;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Optional NeoForge rough-height provider. Absent DH or a changed signature leaves it alone. */
@Pseudo
@Mixin(
    targets =
        "com.seibel.distanthorizons.common.wrappers.worldGeneration.DhRoughSurfaceGenerator_neoforge",
    remap = false)
abstract class HorizonSurfaceMixin {
  @Inject(
      method =
          "findYAboveSurface(Lcom/seibel/distanthorizons/common/wrappers/worldGeneration/DhRoughSurfaceGenerator$GenParams_neoforge;II)I",
      at = @At("RETURN"),
      cancellable = true,
      require = 0)
  private static void descent$relief(
      @Coerce Object params, int x, int z, CallbackInfoReturnable<Integer> ci) {
    int height = ci.getReturnValueI();
    int next = HorizonSurface.adjust(params, x, z, height);
    if (next != height) ci.setReturnValue(next);
  }
}
