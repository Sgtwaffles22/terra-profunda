package descent.mixin;

import descent.FeatureBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlacedFeature.class)
abstract class PlacedFeatureMixin {
  // Suppress only the top-level decoration call replaced by our pass.
  @Inject(method = "placeWithBiomeCheck", at = @At("HEAD"), cancellable = true)
  private void descent$defer(
      WorldGenLevel world,
      ChunkGenerator gen,
      RandomSource rng,
      BlockPos origin,
      CallbackInfoReturnable<Boolean> cir) {
    if (world instanceof WorldGenRegion
        && descent.Depth.supported(world.getMinBuildHeight())
        && origin.getY() == world.getMinBuildHeight()
        && FeatureBridge.managed(gen, (PlacedFeature) (Object) this)) cir.setReturnValue(false);
  }
}
