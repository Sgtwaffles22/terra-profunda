package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import descenthorizons.SurfaceColumns;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FullDataToRenderDataTransformer.class, remap = false)
abstract class CachedSurfaceMixin {
  @ModifyExpressionValue(
      method = "transformCompleteFullDataToColumnData",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/dataObjects/fullData/sources/FullDataSourceV2;getColumnAtRelPos(II)Lit/unimi/dsi/fastutil/longs/LongArrayList;"))
  private static LongArrayList descentHorizons$view(
      LongArrayList column,
      @Local(argsOnly = true) IClientLevelWrapper level) {
    return SurfaceColumns.enabled(level)
        ? SurfaceColumns.view(column, level.getMinHeight())
        : column;
  }
}
