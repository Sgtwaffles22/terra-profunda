package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WetSpongeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(WetSpongeBlock.class)
abstract class HotSpongeMixin {
  @Redirect(
      method = "onPlace",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/level/dimension/DimensionType;ultraWarm()Z"))
  private boolean descent$dry(
      DimensionType type,
      BlockState state,
      Level level,
      BlockPos pos,
      BlockState old,
      boolean moving) {
    return type.ultraWarm() || NetherRegion.underground(level, pos);
  }
}
