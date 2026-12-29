package descenthorizons.mixin;

import com.seibel.distanthorizons.core.generation.queues.WorldGenerationQueue;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import descent.DistantWork;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = WorldGenerationQueue.class, remap = false)
abstract class DirectionMixin {
  @Shadow @Final private IDhServerLevel level;

  // Bias only the distance comparison in this one dequeue, never the requested area,
  // generation origin, chunk coordinates, task count, or DH's distance settings.
  @ModifyVariable(method = "tryStartNextWorldGenTask", at = @At("HEAD"), argsOnly = true, index = 1)
  private DhBlockPos2D descentHorizons$ahead(DhBlockPos2D actual) {
    if (actual == null || level == null) return actual;
    var wrapper = level.getServerLevelWrapper();
    if (wrapper == null) return actual;
    var lead = DistantWork.heading(wrapper.getWrappedMcObject());
    return lead.x() == 0 && lead.z() == 0
        ? actual
        : new DhBlockPos2D(actual.x + lead.x(), actual.z + lead.z());
  }
}
