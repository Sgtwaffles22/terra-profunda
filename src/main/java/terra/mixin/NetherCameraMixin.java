package terra.mixin;

import terra.NetherView;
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
  private void terra$camera(
      BlockGetter level,
      Entity viewer,
      boolean detached,
      boolean mirror,
      float partial,
      CallbackInfo ci) {
    NetherView.update(level, getBlockPosition());
  }

  @Inject(method = "reset", at = @At("HEAD"))
  private void terra$reset(CallbackInfo ci) {
    terra.ShaftSight.reset();
    NetherView.reset();
  }
}
