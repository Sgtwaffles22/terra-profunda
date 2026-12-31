package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import descenthorizons.OceanColumns;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import descenthorizons.MeshFilters;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Redirect;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FullDataToRenderDataTransformer.class, remap = false)
abstract class OceanColumnMixin {
  @Inject(method = "setRenderColumnView", at = @At("HEAD"))
  private static void descentHorizons$filters(
      CallbackInfo ci, @Share("filters") LocalRef<MeshFilters> local) {
    local.set(OceanColumns.filters());
  }

  // In DH 3.5.0 local 32 is the current packed point's palette ID. It only
  // selects a slot. Every hit also checks the wrapper and the exact rule set.
  @Redirect(method = "setRenderColumnView",
      at = @At(value = "INVOKE", ordinal = 0,
          target = "Lit/unimi/dsi/fastutil/objects/ObjectOpenHashSet;contains(Ljava/lang/Object;)Z"))
  private static boolean descentHorizons$ignored(ObjectOpenHashSet<?> filter, Object state,
      @Local(index = 32) int id, @Share("filters") LocalRef<MeshFilters> local) {
    var cache = local.get();
    return cache == null ? filter.contains(state) : cache.contains(0, filter, state, id);
  }

  @Redirect(method = "setRenderColumnView",
      at = @At(value = "INVOKE", ordinal = 1,
          target = "Lit/unimi/dsi/fastutil/objects/ObjectOpenHashSet;contains(Ljava/lang/Object;)Z"))
  private static boolean descentHorizons$cave(ObjectOpenHashSet<?> filter, Object state,
      @Local(index = 32) int id, @Share("filters") LocalRef<MeshFilters> local) {
    var cache = local.get();
    return cache == null ? filter.contains(state) : cache.contains(1, filter, state, id);
  }

  @Redirect(method = "setRenderColumnView",
      at = @At(value = "INVOKE", ordinal = 2,
          target = "Lit/unimi/dsi/fastutil/objects/ObjectOpenHashSet;contains(Ljava/lang/Object;)Z"))
  private static boolean descentHorizons$water(ObjectOpenHashSet<?> filter, Object state,
      @Local(index = 32) int id, @Share("filters") LocalRef<MeshFilters> local) {
    var cache = local.get();
    return cache == null ? filter.contains(state) : cache.contains(2, filter, state, id);
  }

  @ModifyExpressionValue(
      method = "transformCompleteFullDataToColumnData",
      at = @At(value = "INVOKE", target =
          "Lcom/seibel/distanthorizons/core/dataObjects/fullData/sources/FullDataSourceV2;getColumnAtRelPos(II)Lit/unimi/dsi/fastutil/longs/LongArrayList;"))
  private static LongArrayList descentHorizons$oceanColumn(
      LongArrayList column, @Local(argsOnly = true) FullDataSourceV2 source) {
    return OceanColumns.view(source.mapping, column);
  }
}
