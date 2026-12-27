package descent.mixin;

import descent.LavaFlow;
import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LiquidBlock.class)
abstract class DeepLiquidMixin {
  // Direct world placements from machines that bypass both bucket and FluidType.
  // Never scan old sections, drain inventories or rewrite waterlogged blocks.
  @Inject(method = "onPlace", at = @At("HEAD"), cancellable = true)
  private void descent$steam(
      BlockState state,
      Level level,
      BlockPos pos,
      BlockState old,
      boolean moving,
      CallbackInfo ci) {
    if (pos.getY() <= NetherRegion.TOP
        && state.is(Blocks.WATER)
        && !old.is(Blocks.WATER)
        && !level.isClientSide
        && NetherRegion.underground(level, pos)) {
      level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
      level.levelEvent(LevelEvent.LAVA_FIZZ, pos, 0);
      ci.cancel();
    }
  }

  @Redirect(
      method = {"onPlace", "neighborChanged"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;I)V"))
  private void descent$tick(Level level, BlockPos pos, Fluid fluid, int delay) {
    level.scheduleTick(pos, fluid, LavaFlow.delay(level, pos, fluid, delay));
  }

  @Redirect(
      method = "updateShape",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/LevelAccessor;scheduleTick(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/material/Fluid;I)V"))
  private void descent$shape(LevelAccessor level, BlockPos pos, Fluid fluid, int delay) {
    level.scheduleTick(pos, fluid, LavaFlow.delay(level, pos, fluid, delay));
  }
}
