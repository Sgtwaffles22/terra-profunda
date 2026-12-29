package descent.mixin;

import descent.DeepOres;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(OreFeature.class)
abstract class OreBoundsMixin {
  @Inject(method = "canPlaceOre", at = @At("HEAD"), cancellable = true)
  private static void descent$bounds(
      BlockState state,
      Function<BlockPos, BlockState> lookup,
      RandomSource random,
      OreConfiguration config,
      OreConfiguration.TargetBlockState target,
      BlockPos.MutableBlockPos pos,
      CallbackInfoReturnable<Boolean> result) {
    if (config instanceof DeepOres.Bounded b && (pos.getY() < b.minY || pos.getY() > b.maxY))
      result.setReturnValue(false);
  }
}
