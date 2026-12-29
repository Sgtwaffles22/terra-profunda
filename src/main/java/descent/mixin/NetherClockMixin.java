package descent.mixin;

import descent.NetherView;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.item.ItemProperties$1")
abstract class NetherClockMixin {
  @Redirect(
      method = "unclampedCall",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/level/dimension/DimensionType;natural()Z"),
      require = 0)
  private boolean descent$clock(DimensionType type) {
    return !NetherView.active() && type.natural();
  }
}
