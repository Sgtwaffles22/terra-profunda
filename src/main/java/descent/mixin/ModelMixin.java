package descent.mixin;

import descent.Denizens;
import descent.Descent;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Reuse game renderers for matching subclasses. Entity registries are bound before resource reload.
 */
@Mixin(targets = "net.minecraft.client.renderer.entity.EntityRenderers")
abstract class ModelMixin {
  @Shadow @Final private static Map<EntityType<?>, Object> PROVIDERS;

  @Inject(
      method = {"createEntityRenderers", "validateRegistrations"},
      at = @At("HEAD"))
  private static void descent$renderers(CallbackInfoReturnable<?> ci) {
    PROVIDERS.putIfAbsent(Descent.LIFT.get(), PROVIDERS.get(EntityType.BLOCK_DISPLAY));
    PROVIDERS.putIfAbsent(Denizens.WEAVER.get(), PROVIDERS.get(EntityType.SPIDER));
    PROVIDERS.putIfAbsent(Denizens.EMBER.get(), PROVIDERS.get(EntityType.BLAZE));
    PROVIDERS.putIfAbsent(Denizens.FOREMAN.get(), PROVIDERS.get(EntityType.ZOMBIE));
    PROVIDERS.putIfAbsent(Denizens.KING.get(), PROVIDERS.get(EntityType.ZOMBIE));
  }
}
