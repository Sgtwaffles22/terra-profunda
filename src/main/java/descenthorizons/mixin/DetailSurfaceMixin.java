package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.step.StepSurface_neoforge;
import descent.DistantWork;
import descent.Strata;
import descenthorizons.SurfaceSamples;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = StepSurface_neoforge.class, remap = false)
abstract class DetailSurfaceMixin {
  @WrapOperation(
      method = "generateGroup",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/chunk/ChunkGenerator;buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V"))
  private void descentHorizons$surface(
      ChunkGenerator generator,
      WorldGenRegion region,
      StructureManager manager,
      RandomState random,
      ChunkAccess chunk,
      Operation<Void> original) {
    if (region instanceof DistantWork.Region
        && DistantWork.temporary(chunk)
        && generator.getBiomeSource() instanceof Strata) {
      try (var samples = new SurfaceSamples(chunk)) {
        original.call(generator, region, manager, random, chunk);
      }
    } else {
      original.call(generator, region, manager, random, chunk);
    }
  }
}
