package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import descenthorizons.SurfaceColumns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DhLightingEngine.class, remap = false)
abstract class SkyLightMixin {
  // Only the vertical skylight loop reads the dimension origin as a scan bound.
  @WrapOperation(method = "lightChunk(Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;Ljava/util/ArrayList;IZZ)I",
      at = @At(value = "INVOKE", target = "Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;getInclusiveMinBuildHeight()I"))
  private int descentHorizons$sky(IChunkWrapper chunk, Operation<Integer> original) {
    int min = original.call(chunk);
    return chunk instanceof SurfaceColumns.Scan scan && scan.descentHorizons$bounded() ? 0 : min;
  }
}
