package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.DhLitWorldGenRegion_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.step.StepFeatures_neoforge;
import descenthorizons.ScratchHeights;
import java.util.Set;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = StepFeatures_neoforge.class, remap = false)
abstract class FeatureHeightsMixin {

  @WrapOperation(
      method = "generateGroup",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/Heightmap;primeHeightmaps(Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/Set;)V"),
      require = 0)
  private void descentHorizons$prime(
      ChunkAccess chunk,
      Set<Heightmap.Types> maps,
      Operation<Void> original,
      @Local(argsOnly = true) DhLitWorldGenRegion_neoforge region) {
    if (!ScratchHeights.prime(region.getLevel(), chunk, maps)) original.call(chunk, maps);
  }
}
