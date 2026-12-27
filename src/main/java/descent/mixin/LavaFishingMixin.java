package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(
    targets = "com.scouter.netherdepthsupgrade.entity.entities.LavaFishingBobberEntity",
    remap = false)
abstract class LavaFishingMixin {
  // Only the loot selector. The bobber's check that a hooked entity still
  // belongs to the same world must continue to compare physical dimensions.
  @Redirect(
      method =
          "getFishingLootTable(Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/world/level/storage/loot/LootTable;",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"),
      require = 0)
  private ResourceKey<Level> descent$fishingDimension(ServerLevel level) {
    return NetherRegion.dimensionAt(level, ((Entity) (Object) this).getBlockY());
  }
}
