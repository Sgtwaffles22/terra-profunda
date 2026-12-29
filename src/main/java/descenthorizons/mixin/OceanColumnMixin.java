package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import descenthorizons.OceanColumns;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FullDataToRenderDataTransformer.class, remap = false)
abstract class OceanColumnMixin {
  @ModifyExpressionValue(
      method = "transformCompleteFullDataToColumnData",
      at = @At(value = "INVOKE", target =
          "Lcom/seibel/distanthorizons/core/dataObjects/fullData/sources/FullDataSourceV2;getColumnAtRelPos(II)Lit/unimi/dsi/fastutil/longs/LongArrayList;"))
  private static LongArrayList descentHorizons$oceanColumn(
      LongArrayList column, @Local(argsOnly = true) FullDataSourceV2 source) {
    return OceanColumns.view(source.mapping, column);
  }
}
