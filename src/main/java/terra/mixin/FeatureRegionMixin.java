package terra.mixin;

import terra.FeatureBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// A decoration region is local to this chunk task. Restrict ordinary block writes
// from nested trees, patches etc. as well as their starting positions.
@Mixin(WorldGenRegion.class)
abstract class FeatureRegionMixin implements FeatureBridge.Region {
  @Unique private int terra$min = Integer.MIN_VALUE;
  @Unique private int terra$max = Integer.MAX_VALUE;

  public void terra$limit(int low, int high) {
    terra$min = low;
    terra$max = high;
  }

  @Inject(method = "ensureCanWrite", at = @At("HEAD"), cancellable = true)
  private void terra$bounds(BlockPos p, CallbackInfoReturnable<Boolean> cir) {
    if (p.getY() < terra$min || p.getY() > terra$max) cir.setReturnValue(false);
  }
}
