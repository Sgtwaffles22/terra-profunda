package descenthorizons.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import descent.HorizonProgress;
import descenthorizons.PreviewPermit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FullDataToRenderDataTransformer.class, remap = false)
abstract class CoverageMixin {
  @Inject(method = "transformFullDataToRenderSource", at = @At("HEAD"))
  private static void descentHorizons$cached(
      CallbackInfoReturnable<?> ci,
      @Local(argsOnly = true) FullDataSourceV2 source,
      @Local(argsOnly = true) IClientLevelWrapper wrapper) {
    if (wrapper != null && HorizonProgress.view() != null)
      PreviewPermit.sample(wrapper.getWrappedMcObject(), source, false);
  }
}
