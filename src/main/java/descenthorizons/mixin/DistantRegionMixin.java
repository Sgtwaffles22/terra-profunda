package descenthorizons.mixin;

import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.DhLitWorldGenRegion_neoforge;
import descent.DistantWork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DhLitWorldGenRegion_neoforge.class, remap = false)
abstract class DistantRegionMixin implements DistantWork.Region {
  // DH overrides setBlock and writes directly to ProtoChunk, without checking
  // ensureCanWrite. Clip structures that straddle zero (e.g. mineshaft supports).
  @Inject(method = "setBlock", at = @At("HEAD"), cancellable = true)
  private void descentHorizons$limitWrites(
      BlockPos pos,
      BlockState state,
      int flags,
      int depth,
      CallbackInfoReturnable<Boolean> result) {
    if (pos.getY() >= 0) return;
    var world = ((WorldGenRegion) (Object) this).getLevel();
    if (descenthorizons.SurfaceColumns.enabled(world)) result.setReturnValue(false);
  }
}
