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

  // A tree or fungus in the adjacent chunk can grow across the border after the
  // station has finished placing its rails. Preserve the passenger clearance.
  @Inject(method = "ensureCanWrite", at = @At("RETURN"), cancellable = true)
  private void descent$clearance(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
    if (descent.api.Links.transport == null || pos.getY() >= -64 || !result.getReturnValueZ())
      return;
    var region = (WorldGenRegion) (Object) this;
    var center = region.getCenter();
    int x = pos.getX() >> 4, z = pos.getZ() >> 4;
    if (descent$min == Integer.MIN_VALUE && center.x == x && center.z == z) return;
    if (!descent.Depth.matches(region.getLevel())) return;
    var chunk = region.getChunk(x, z);
    if (!chunk.hasAnyStructureReferences()) return;
    for (var structure : chunk.getAllReferences().keySet()) {
      if (!(structure instanceof descent.api.Landmark site) || site.district() < 0) continue;
      for (int i = 0; i <= 2; i++) {
        var at = pos.below(i);
        if (chunk.getBlockState(at).is(net.minecraft.tags.BlockTags.RAILS)) {
          result.setReturnValue(false);
          return;
        }
      }
      return;
    }
  }
}
