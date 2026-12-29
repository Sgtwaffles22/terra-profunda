package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.llamalad7.mixinextras.sugar.Local;
import descent.*;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class ScratchBiomesMixin {
  @WrapOperation(
      method = "doCreateBiomes",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/chunk/ChunkAccess;fillBiomesFromNoise(Lnet/minecraft/world/level/biome/BiomeResolver;Lnet/minecraft/world/level/biome/Climate$Sampler;)V"))
  private void descentHorizons$biomes(
      ChunkAccess chunk,
      BiomeResolver resolver,
      Climate.Sampler sampler,
      Operation<Void> original,
      @Local(argsOnly = true) StructureManager structures) {
    // A blending or retrogen wrapper owns its resolver and must run as-is.
    if (!(structures instanceof DistantWork.Structures)
        || !DistantWork.temporary(chunk)
        || !(resolver instanceof Strata source)
        || !source.continuous) {
      original.call(chunk, resolver, sampler);
      return;
    }
    var scratch = new ScratchBiomes(source, chunk, sampler);
    original.call(chunk, scratch, sampler);
    scratch.finish();
  }
}
