package descent.mixin;

import descent.Descent;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the lift uses a vanilla display renderer. */
@Mixin(targets = "net.minecraft.client.renderer.entity.EntityRenderers")
abstract class ModelMixin {
  @Shadow @Final private static Map<EntityType<?>, Object> PROVIDERS;

  @Inject(
      method = {"createEntityRenderers", "validateRegistrations"},
      at = @At("HEAD"))
  private static void descent$renderers(CallbackInfoReturnable<?> ci) {
    PROVIDERS.putIfAbsent(Descent.LIFT.get(), PROVIDERS.get(EntityType.BLOCK_DISPLAY));
  }
}
