package descent.mixin;

import descent.Gates;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(NetherPortalBlock.class)
abstract class PortalMixin {
  @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
  private void noLeak(
      BlockState state,
      ServerLevel level,
      BlockPos pos,
      net.minecraft.util.RandomSource random,
      CallbackInfo ci) {
    if (Gates.integrated(level)) ci.cancel();
  }

  @Inject(method = "entityInside", at = @At("HEAD"), cancellable = true)
  private void check(BlockState state, Level level, BlockPos pos, Entity e, CallbackInfo ci) {
    if (level instanceof ServerLevel l && Gates.integrated(l) && !Gates.allowed(e)) {
      if (e instanceof ServerPlayer p && p.tickCount % 20 == 0)
        p.displayClientMessage(
            Component.translatable("descent.locked", Integer.toString(descent.Depth.netherTop(l))),
            true);
      ci.cancel();
    }
  }

  @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
  private void route(
      ServerLevel level, Entity e, BlockPos pos, CallbackInfoReturnable<DimensionTransition> ci) {
    if (Gates.integrated(level)) ci.setReturnValue(Gates.travel(level, e, pos));
  }
}
