package descent.mixin;

import descent.FeatureBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A decoration region is local to this chunk task. Restrict ordinary block writes
// from nested trees, patches etc. as well as their starting positions.
@Mixin(WorldGenRegion.class)
abstract class FeatureRegionMixin implements FeatureBridge.Region {
  @Unique private int descent$min = Integer.MIN_VALUE;
  @Unique private int descent$max = Integer.MAX_VALUE;

  public void descent$limit(int low, int high) {
    descent$min = low;
    descent$max = high;
  }

  @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
  private void descent$bounds(BlockPos p, CallbackInfoReturnable<Boolean> cir) {
    if (p.getY() < descent$min || p.getY() > descent$max) cir.setReturnValue(false);
  }
}
