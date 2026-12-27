package descent.mixin;

import descent.LavaFlow;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LavaFluid.class)
abstract class LavaSpeedMixin {
  @Inject(method = "getSlopeFindDistance", at = @At("HEAD"), cancellable = true)
  private void descent$slope(LevelReader level, CallbackInfoReturnable<Integer> ci) {
    if (LavaFlow.searching(level)) ci.setReturnValue(4);
  }

  // Keep the normal randomized delay multiplier when the height of a lava flow increases.
  @Redirect(
      method = "getSpreadDelay",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/material/LavaFluid;getTickDelay(Lnet/minecraft/world/level/LevelReader;)I"))
  private int descent$delay(
      LavaFluid lava,
      LevelReader access,
      Level level,
      BlockPos pos,
      FluidState old,
      FluidState next) {
    return LavaFlow.delay(level, pos, lava, lava.getTickDelay(access));
  }
}
