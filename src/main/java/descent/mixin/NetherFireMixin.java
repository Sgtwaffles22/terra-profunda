package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(FireBlock.class)
abstract class NetherFireMixin {
  @Redirect(
      method = "tick",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/state/BlockState;isFireSource(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
  private boolean descent$source(
      BlockState state, LevelReader level, BlockPos floor, Direction face) {
    return state.isFireSource(level, floor, face)
        || (floor.getY() < NetherRegion.TOP
            && NetherRegion.underground(level, floor.above())
            && state.is(BlockTags.INFINIBURN_NETHER));
  }
}
