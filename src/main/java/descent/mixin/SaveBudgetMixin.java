package descent.mixin;

import descent.*;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ChunkMap.class)
abstract class SaveBudgetMixin {
  @Shadow @Final private ServerLevel level;

  // Only the opportunistic visible-chunk pass. Never intercept unloads, flushes,
  // shutdown, dirty flags, or the vanilla time-remaining check.
  @ModifyConstant(method = "processUnloads", constant = @Constant(intValue = 20), require = 0)
  private int descent$spread(int limit) {
    return DeepSections.ENABLED && Depth.matches(level) ? Math.min(4, limit) : limit;
  }
}
