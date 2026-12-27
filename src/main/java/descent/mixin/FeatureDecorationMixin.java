package descent.mixin;

import descent.FeatureBridge;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
abstract class FeatureDecorationMixin {
  // The donor biome might be absent from a chunk made up entirely of custom caves.
  // Schedule each adapted feature once even there, without changing the global biome registry.
  @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
  private void descent$decorate(
      WorldGenLevel world, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
    if (world instanceof WorldGenRegion region)
      FeatureBridge.decorate(region, (ChunkGenerator) (Object) this, chunk);
  }
}
