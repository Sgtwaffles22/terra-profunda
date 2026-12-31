package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.generation.AdjacentChunkHolder;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import descenthorizons.LightReach;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = DhLightingEngine.class, remap = false)
abstract class LightQueueMixin {
  @WrapWithCondition(
      method = {
        "lightChunk(Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;Ljava/util/ArrayList;IZZ)I",
        "propagateChunkLightPosList"
      },
      at =
          @At(
              value = "INVOKE",
              ordinal = 0,
              target =
                  "Lcom/seibel/distanthorizons/core/generation/DhLightingEngine$StableLightPosStack;push(IIII)V"),
      require = 2)
  private boolean descentHorizons$canReach(@Coerce Object queue, int x, int y, int z, int light) {
    // DH writes the current light before enqueueing. Level one cannot propagate.
    return LightReach.reaches(x, z, light == 1 ? 0 : light);
  }

  // DH loses at least one level on this step. Reject a neighbor only if even
  // an unobstructed path from it cannot light the retained center. The scope
  // is set exclusively around the block-light bake with disposable neighbors.
  @Redirect(
      method = "propagateChunkLightPosList",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/generation/AdjacentChunkHolder;getByBlockPos(II)Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;"),
      require = 0)
  private IChunkWrapper descentHorizons$neighbor(
      AdjacentChunkHolder area, int x, int z, @Local(index = 13) int light) {
    return LightReach.reaches(x, z, light - 1) ? area.getByBlockPos(x, z) : null;
  }
}
