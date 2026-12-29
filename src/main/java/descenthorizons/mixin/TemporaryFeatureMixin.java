package descenthorizons.mixin;

import descent.Depth;
import descent.DistantWork;
import descent.Strata;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ConfiguredFeature.class)
abstract class TemporaryFeatureMixin {
  // Only after placement modifiers chose an actual Y. The initial placement
  // origin of surface trees is also the world bottom and must never be filtered.
  @Inject(method = "place", at = @At("HEAD"), cancellable = true)
  private void descentHorizons$underground(
      WorldGenLevel level,
      ChunkGenerator generator,
      RandomSource random,
      BlockPos pos,
      CallbackInfoReturnable<Boolean> result) {
    if (pos.getY() < 0
        && level instanceof DistantWork.Region
        && generator.getBiomeSource() instanceof Strata
        && Depth.supported(level.getMinBuildHeight())) result.setReturnValue(false);
  }
}
