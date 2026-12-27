package descent.mixin;

import descent.LavaFlow;
import descent.api.NetherRegion;
import java.util.Map;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FlowingFluid.class)
abstract class FluidFlowMixin {
  @Shadow
  protected abstract int getDropOff(LevelReader level);

  @Shadow
  protected abstract Map<Direction, FluidState> getSpread(
      Level level, BlockPos pos, BlockState state);

  @Unique
  private boolean descent$lava() {
    return (Object) this == Fluids.LAVA || (Object) this == Fluids.FLOWING_LAVA;
  }

  // Intercept falling water before it can destroy a block below the boundary.
  @Inject(method = "spreadTo", at = @At("HEAD"), cancellable = true)
  private void descent$stopWater(
      LevelAccessor level,
      BlockPos pos,
      BlockState state,
      Direction direction,
      FluidState incoming,
      CallbackInfo ci) {
    if (pos.getY() <= NetherRegion.TOP
        && ((Object) this == Fluids.WATER || (Object) this == Fluids.FLOWING_WATER)
        && NetherRegion.underground(level, pos)) ci.cancel();
  }

  @Redirect(
      method = "spreadToSides",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/material/FlowingFluid;getDropOff(Lnet/minecraft/world/level/LevelReader;)I"))
  private int descent$sideLoss(
      FlowingFluid self,
      LevelReader access,
      Level level,
      BlockPos pos,
      FluidState fluid,
      BlockState state) {
    return descent$lava() && NetherRegion.underground(level, pos) ? 1 : getDropOff(access);
  }

  @Redirect(
      method = "getNewLiquid",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/material/FlowingFluid;getDropOff(Lnet/minecraft/world/level/LevelReader;)I"))
  private int descent$newLoss(
      FlowingFluid self, LevelReader access, Level level, BlockPos pos, BlockState state) {
    return descent$lava() && NetherRegion.underground(level, pos) ? 1 : getDropOff(access);
  }

  @Redirect(
      method = "spreadToSides",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/material/FlowingFluid;getSpread(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Ljava/util/Map;"))
  private Map<Direction, FluidState> descent$search(
      FlowingFluid self, Level level, BlockPos pos, BlockState state) {
    if (!descent$lava()) return getSpread(level, pos, state);
    var previous = LavaFlow.swapSearch(NetherRegion.underground(level, pos) ? level : null);
    try {
      return getSpread(level, pos, state);
    } finally {
      LavaFlow.swapSearch(previous);
    }
  }
}
