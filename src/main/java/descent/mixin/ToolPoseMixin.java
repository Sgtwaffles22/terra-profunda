package descent.mixin;

import descent.client.GearMotion;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class ToolPoseMixin {
  @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
  private void descent$pose(
      LivingEntity entity,
      float limb,
      float stride,
      float age,
      float yaw,
      float pitch,
      CallbackInfo ci) {
    if (entity instanceof Player player)
      GearMotion.third((PlayerModel<?>) (Object) this, player, age);
  }
}
