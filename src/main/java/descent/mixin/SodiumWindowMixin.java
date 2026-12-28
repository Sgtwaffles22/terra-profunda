package descent.mixin;

import descent.ShaftSight;
import descent.VerticalRender;
import descent.VerticalWindow;
import net.minecraft.world.level.Level;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(
    targets = "net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager",
    remap = false)
abstract class SodiumWindowMixin implements VerticalWindow.Sections {
  @Unique private VerticalWindow descent$window;

  // Bind only to the known renderer layout. Other versions keep their original chunk loops.
  @Inject(
      method =
          "<init>(Lnet/minecraft/client/multiplayer/ClientLevel;ILnet/caffeinemc/mods/sodium/client/render/chunk/translucent_sorting/SortBehavior;Lnet/caffeinemc/mods/sodium/client/gl/device/CommandList;)V",
      at = @At("RETURN"),
      require = 0)
  private void descent$init(
      @Coerce Object level,
      int horizontal,
      @Coerce Object sort,
      @Coerce Object commands,
      CallbackInfo ci) {
    if (level instanceof Level world) descent$window = VerticalRender.sodium(world, horizontal);
    ShaftSight.active = descent$window != null && descent$window.fullDepth;
  }

  @Inject(method = "onChunkAdded(II)V", at = @At("HEAD"), cancellable = true, require = 0)
  private void descent$add(int x, int z, CallbackInfo ci) {
    if (descent$window == null) return;
    descent$window.add(x, z);
    ci.cancel();
  }

  @Inject(method = "onChunkRemoved(II)V", at = @At("HEAD"), cancellable = true, require = 0)
  private void descent$remove(int x, int z, CallbackInfo ci) {
    if (descent$window == null) return;
    descent$window.remove(x, z, this);
    ci.cancel();
  }

  // Sodium has processed readiness events, and has not yet built the visibility graph.
  @Inject(method = "prepareFrame(Lorg/joml/Vector3dc;)V", at = @At("RETURN"), require = 0)
  private void descent$frame(Vector3dc camera, CallbackInfo ci) {
    ShaftSight.active = descent$window != null && descent$window.fullDepth;
    if (descent$window != null) descent$window.frame(camera, this, VerticalRender.motion());
  }
}
