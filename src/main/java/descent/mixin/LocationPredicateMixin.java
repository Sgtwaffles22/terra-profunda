package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.advancements.critereon.LocationPredicate;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LocationPredicate.class)
abstract class LocationPredicateMixin {
  // Substitute just the dimension operand. Keep every other condition, including
  // position bounds and loaded-chunk checks, in Minecraft's original predicate.
  @Redirect(
      method = "matches",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"))
  private ResourceKey<Level> descent$localDimension(
      ServerLevel level, ServerLevel input, double x, double y, double z) {
    return NetherRegion.dimensionAt(level, Mth.floor(y));
  }
}
