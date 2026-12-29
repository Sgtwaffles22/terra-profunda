package descent.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import descent.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ServerLevel.class)
abstract class RandomSectionMixin {
  @WrapOperation(
      method = "tickChunk",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/chunk/LevelChunkSection;getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;"),
      require = 0)
  private BlockState descent$sample(
      LevelChunkSection section, int x, int y, int z, Operation<BlockState> original) {
    if (DeepSections.ENABLED && Depth.supported(((ServerLevel) (Object) this).getMinBuildHeight()))
      return DeepSections.randomState(section, x, y, z);
    return original.call(section, x, y, z);
  }
}
