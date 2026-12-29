package descent.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import descent.gear.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import org.spongepowered.asm.mixin.*;

@Mixin(ServerPlayerGameMode.class)
abstract class SeamHammerMixin {
  @Shadow @Final protected ServerPlayer player;
  @Unique private boolean descent$cutting;

  @WrapMethod(method = "destroyBlock")
  private boolean descent$mine(BlockPos pos, Operation<Boolean> original) {
    if (descent$cutting || !(player.getMainHandItem().getItem() instanceof Equipment.Hammer))
      return original.call(pos);
    var tool = player.getMainHandItem();
    var state = SeamCut.start(player, pos, tool);
    if (state == null) return original.call(pos);
    var side = player.getDirection().getClockWise();
    var level = player.serverLevel();
    descent$cutting = true;
    try {
      boolean ok = original.call(pos);
      if (ok && level == player.serverLevel()) SeamCut.sides(player, pos, tool, state, side);
      return ok;
    } finally {
      descent$cutting = false;
    }
  }
}
