package descent.mixin;

import descent.DeepOres;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.placement.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HeightRangePlacement.class)
abstract class OreHeightMixin implements DeepOres.HeightSampler {
  @Shadow @Final private HeightProvider height;

  @Override
  public HeightProvider descent$provider() {
    return height;
  }

  // Prevent the normal biome decoration pass from duplicating a repeated deep placement.
  @Inject(method = "getPositions", at = @At("HEAD"), cancellable = true)
  private void descent$singlePass(
      PlacementContext context,
      RandomSource random,
      BlockPos origin,
      CallbackInfoReturnable<Stream<BlockPos>> result) {
    var surface = DeepOres.surface(context);
    if (surface == null) return;
    if (surface.getMinGenY() != -64) {
      result.setReturnValue(Stream.empty());
      return;
    }
    int y = height.sample(random, surface);
    result.setReturnValue(y >= -64 ? Stream.of(origin.atY(y)) : Stream.empty());
  }
}
