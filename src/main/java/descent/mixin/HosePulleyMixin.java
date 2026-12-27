package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.transfer.FluidFillingBehaviour", remap = false)
abstract class HosePulleyMixin {
  @Redirect(
      method = "tryDeposit",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;dimensionType()Lnet/minecraft/world/level/dimension/DimensionType;"),
      require = 0)
  private DimensionType descent$hose(Level level, Fluid fluid, BlockPos outlet, boolean simulate) {
    return NetherRegion.mechanicsAt(level, outlet);
  }
}
