package descent.mixin;

import descent.NetherView;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.CompassItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.item.ItemProperties")
abstract class NetherCompassMixin {
  // The lodestone branch returns before this call. Recovery compasses have a separate target.
  @Redirect(
      method = "lambda$static$11",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/item/CompassItem;getSpawnPosition(Lnet/minecraft/world/level/Level;)Lnet/minecraft/core/GlobalPos;"),
      require = 0)
  private static GlobalPos descent$compass(Level level) {
    return NetherView.active() && level.dimension() == Level.OVERWORLD
        ? null
        : CompassItem.getSpawnPosition(level);
  }
}
