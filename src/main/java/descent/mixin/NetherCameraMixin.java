package descent.mixin;

import descent.NetherView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.Camera")
abstract class NetherCameraMixin {
  @Shadow
  public abstract BlockPos getBlockPosition();

  @Inject(method = "setup", at = @At("RETURN"))
  private void descent$camera(
      BlockGetter level,
      Entity viewer,
      boolean detached,
      boolean mirror,
      float partial,
      CallbackInfo ci) {
    NetherView.update(level, getBlockPosition());
  }

  @Inject(method = "reset", at = @At("HEAD"))
  private void descent$reset(CallbackInfo ci) {
    descent.ShaftSight.active = false;
    NetherView.reset();
  }
}
