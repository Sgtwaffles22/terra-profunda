package descent.mixin;

import descent.Gates;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({AbstractPiglin.class, Hoglin.class})
abstract class ConversionMixin {
  // Template-spawned bastion guards bypass normal biome spawn events.
  @Inject(method = "isConverting", at = @At("HEAD"), cancellable = true)
  private void descent$protectResidents(CallbackInfoReturnable<Boolean> cir) {
    Entity entity = (Entity) (Object) this;
    if (entity.getBlockY() <= -1000
        && entity.level() instanceof ServerLevel level
        && Gates.integrated(level)
        && entity.getBlockY() <= descent.Depth.netherTop(level)) cir.setReturnValue(false);
  }
}
