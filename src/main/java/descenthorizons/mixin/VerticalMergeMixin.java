package descenthorizons.mixin;

import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import descenthorizons.VerticalMerge;
import descenthorizons.SizeOrder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderDataPointReducingList.class, remap = false)
abstract class VerticalMergeMixin {
  @Shadow
  private int tryMergeStep1(int node, boolean backwards) {
    throw new AssertionError();
  }

  @Inject(method = "sortBySize", at = @At("HEAD"), cancellable = true)
  private void descentHorizons$sizeKeys(int count, CallbackInfo callback) {
    if (SizeOrder.sort((RenderDataPointReducingList) (Object) this, count)) callback.cancel();
  }

  @Inject(method = "sortByPosition", at = @At("HEAD"), cancellable = true)
  private void descentHorizons$useOrderedColumn(int count, CallbackInfo callback) {
    var list = (RenderDataPointReducingList) (Object) this;
    if (VerticalMerge.sortIfOrdered(list, count)) callback.cancel();
  }

  @Inject(method = "mergeConnectedSegments", at = @At("HEAD"), cancellable = true)
  private void descentHorizons$skipRejected(int limit, CallbackInfoReturnable<Boolean> result) {
    var list = (RenderDataPointReducingList) (Object) this;
    if (list.getSizeWithAir() < 16) return;
    result.setReturnValue(VerticalMerge.run(list, limit, node -> tryMergeStep1(node, false)));
  }
}
