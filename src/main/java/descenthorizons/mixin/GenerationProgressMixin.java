package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.seibel.distanthorizons.core.file.fullDatafile.GeneratedFullDataSourceProvider;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataSourceProviderV2;
import com.seibel.distanthorizons.core.generation.tasks.DataSourceRetrievalResult;
import com.seibel.distanthorizons.core.generation.tasks.ERetrievalResultState;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import descent.HorizonProgress;
import descenthorizons.PreviewPermit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GeneratedFullDataSourceProvider.class, remap = false)
abstract class GenerationProgressMixin extends FullDataSourceProviderV2 {
  private GenerationProgressMixin() throws Exception {
    super(null, null);
  }

  @ModifyExpressionValue(
      method = "canQueueRetrievalNow(Z)Z",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/api/internal/chunkUpdating/WorldChunkUpdateManager;getTotalQueuedCount()I"))
  private int descentHorizons$nearby(int queued) {
    return PreviewPermit.nearby(queued);
  }

  // Inspect a completed source only while DH still owns it, before it returns to the pool.
  @Inject(method = "onWorldGenTaskComplete", at = @At("HEAD"))
  private void descentHorizons$complete(
      Long pos, DataSourceRetrievalResult result, Throwable error, CallbackInfo ci) {
    if (error != null
        || result == null
        || result.state != ERetrievalResultState.SUCCESS
        || HorizonProgress.view() == null
        || !(level instanceof IDhServerLevel local)
        || local.getServerLevelWrapper() == null) return;
    Object world = local.getServerLevelWrapper().getWrappedMcObject();
    if (HorizonProgress.owns(world)) PreviewPermit.sample(world, result.dataSource, true);
  }
}
