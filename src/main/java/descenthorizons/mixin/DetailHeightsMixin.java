package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import descenthorizons.ScratchHeights;
import java.util.Set;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DhChunkGenerator_neoforge.class, remap = false)
abstract class DetailHeightsMixin {
  @Shadow @Final private IDhServerLevel dhServerLevel;

  @WrapOperation(
      method = "generateDirect",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/Heightmap;primeHeightmaps(Lnet/minecraft/world/level/chunk/ChunkAccess;Ljava/util/Set;)V"),
      require = 0)
  private void descentHorizons$prime(
      ChunkAccess chunk, Set<Heightmap.Types> maps, Operation<Void> original) {
    if (!ScratchHeights.prime(
        dhServerLevel.getServerLevelWrapper() == null
            ? null
            : dhServerLevel.getServerLevelWrapper().getWrappedMcObject(),
        chunk,
        maps)) original.call(chunk, maps);
  }
}
