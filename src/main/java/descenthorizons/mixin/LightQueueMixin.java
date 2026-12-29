package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import descenthorizons.LightReach;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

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
    return LightReach.reaches(x, z, light);
  }
}
