package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(FluidType.class)
abstract class HotFluidTypeMixin {
  @Redirect(
      method = "isVaporizedOnPlacement",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/level/dimension/DimensionType;ultraWarm()Z"))
  private boolean descent$isVaporizedOnPlacement(
      DimensionType type, Level level, BlockPos pos, FluidStack stack) {
    return type.ultraWarm() || NetherRegion.underground(level, pos);
  }
}
