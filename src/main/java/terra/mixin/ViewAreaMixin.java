package terra.mixin;

import terra.VerticalRender;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.ViewArea")
abstract class ViewAreaMixin implements VerticalRender.View {
  @Shadow @Final protected Level level;

  @Shadow
  public abstract int getViewDistance();

  @Unique private int terra$radius;

  @Inject(method = "<init>", at = @At("RETURN"), require = 0)
  private void terra$init(CallbackInfo ci) {
    terra$radius = VerticalRender.radius(level);
  }

  public int terra$verticalDistance() {
    return terra$radius == 0
        ? getViewDistance()
        : Math.min(getViewDistance(), terra$radius + Math.abs(VerticalRender.motion()));
  }
}
