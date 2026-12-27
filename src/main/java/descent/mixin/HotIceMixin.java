package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.IceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(IceBlock.class)
abstract class HotIceMixin {
  @Redirect(
      method = "playerDestroy",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/level/dimension/DimensionType;ultraWarm()Z"))
  private boolean descent$playerDestroy(
      DimensionType type,
      Level level,
      Player player,
      BlockPos pos,
      BlockState state,
      BlockEntity entity,
      ItemStack tool) {
    return type.ultraWarm() || NetherRegion.underground(level, pos);
  }

  @Redirect(
      method = "melt",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/level/dimension/DimensionType;ultraWarm()Z"))
  private boolean descent$melt(DimensionType type, BlockState state, Level level, BlockPos pos) {
    return type.ultraWarm() || NetherRegion.underground(level, pos);
  }
}
