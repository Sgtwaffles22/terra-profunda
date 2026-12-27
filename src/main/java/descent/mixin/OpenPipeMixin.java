package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.OpenEndedPipe", remap = false)
abstract class OpenPipeMixin {
  @Shadow private BlockPos outputPos;

  @Redirect(
      method = "provideFluidToSpace",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/Level;dimensionType()Lnet/minecraft/world/level/dimension/DimensionType;"),
      require = 0)
  private DimensionType descent$outlet(Level level) {
    return NetherRegion.mechanicsAt(level, outputPos);
  }
}
