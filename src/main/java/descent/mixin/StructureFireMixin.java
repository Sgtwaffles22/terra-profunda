package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(
    targets = "com.telepathicgrunt.repurposedstructures.world.features.StructureFire",
    remap = false)
abstract class StructureFireMixin {
  // Repurposed Structures chooses the infiniburn block tag at the feature origin.
  @Redirect(
      method = "place(Lnet/minecraft/world/level/levelgen/feature/FeaturePlaceContext;)Z",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;dimension()Lnet/minecraft/resources/ResourceKey;"),
      require = 0)
  private ResourceKey<Level> descent$fireDimension(
      ServerLevel level, FeaturePlaceContext<?> context) {
    return NetherRegion.dimensionAt(level, context.origin().getY());
  }
}
