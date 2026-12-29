package descent.mixin;

import descent.NetherView;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.Minecraft")
abstract class NetherMusicMixin {
  // Keep biome music eligible for creative players, as in the Nether.
  @Redirect(
      method = "getSituationalMusic",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;dimension()Lnet/minecraft/resources/ResourceKey;",
              ordinal = 1),
      require = 0)
  private ResourceKey<Level> descent$biomeMusic(Level level) {
    return level.dimension() == Level.OVERWORLD && NetherView.active()
        ? Level.NETHER
        : level.dimension();
  }
}
