package probe;

import descent.SurfaceOpenings;
import java.util.List;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Only the disposable test launcher records the proposed excavation. */
@Mixin(targets = "descent.SurfaceOpenings$Cut", remap = false)
abstract class OpeningMixin {
  @Shadow @Final private SurfaceOpenings.Site site;
  @Shadow @Final private int[] top;
  @Shadow @Final private int[] bottom;
  @Shadow @Final private double[] profile;
  @Shadow @Final private ChunkAccess[] chunks;
  @Shadow @Final private List<BoundingBox> reserves;

  @Inject(method = "apply", at = @At("RETURN"))
  private void descentprobe$opening(CallbackInfoReturnable<Boolean> ci) {
    if (Boolean.getBoolean("descentprobe.openings") && ci.getReturnValue()) {
      testmod.OpeningProbe.record(site, top, bottom, profile, chunks, reserves);
    }
  }
}
