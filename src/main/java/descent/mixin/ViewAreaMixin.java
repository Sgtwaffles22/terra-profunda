package descent.mixin;

import descent.VerticalRender;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.ViewArea")
abstract class ViewAreaMixin implements VerticalRender.View {
  @Shadow @Final protected Level level;

  @Shadow
  public abstract int getViewDistance();

  @Unique private int descent$radius;

  @Inject(method = "<init>", at = @At("RETURN"), require = 0)
  private void descent$init(CallbackInfo ci) {
    descent$radius = VerticalRender.radius(level);
  }

  public int descent$verticalDistance() {
    return descent$radius == 0
        ? getViewDistance()
        : Math.min(getViewDistance(), descent$radius + Math.abs(VerticalRender.motion()));
  }
}
