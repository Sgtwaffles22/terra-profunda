package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(RespawnAnchorBlock.class)
abstract class AnchorMixin {
  @Redirect(
      method = "useWithoutItem",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/RespawnAnchorBlock;canSetSpawn(Lnet/minecraft/world/level/Level;)Z"))
  private boolean descent$canSetSpawn(
      Level level, BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
    return NetherRegion.underground(level, pos) || RespawnAnchorBlock.canSetSpawn(level);
  }
}
