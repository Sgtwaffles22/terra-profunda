package descent.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import descent.*;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.GeodeConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Protect just the usable passage. All other geode blocks and the feature RNG stay vanilla. */
@Mixin(GeodeFeature.class)
abstract class GeodeOpeningMixin {
  @Inject(method = "place", at = @At("HEAD"))
  private void descent$findPassage(
      FeaturePlaceContext<GeodeConfiguration> ctx,
      CallbackInfoReturnable<Boolean> result,
      @Share("descentPass") LocalRef<SurfaceOpenings.Passage> ref) {
    if (ctx.level() instanceof WorldGenRegion region
        && !(region instanceof DistantWork.Region)
        && ctx.chunkGenerator().getBiomeSource() instanceof Strata source
        && SurfaceOpenings.enabled(source)) {
      ref.set(SurfaceOpenings.nearby(region));
    }
  }

  @WrapWithCondition(
      method = "place",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/feature/GeodeFeature;safeSetBlock(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Ljava/util/function/Predicate;)V"))
  private boolean descent$preservePassage(
      GeodeFeature geode,
      WorldGenLevel level,
      BlockPos pos,
      BlockState block,
      Predicate<BlockState> replaceable,
      @Share("descentPass") LocalRef<SurfaceOpenings.Passage> ref) {
    return ref.get() == null || !ref.get().contains(pos);
  }
}
