package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import descent.DistantWork;
import descent.Strata;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class TemporaryNoiseMixin {
  // Keep the real cell indices and origin, ending only DH's descending loop
  // before the first negative cell. The surface still uses the original density.
  @ModifyConstant(
      method = "doFill",
      require = 0,
      allow = 1,
      slice =
          @Slice(
              from =
                  @At(
                      value = "INVOKE",
                      target =
                          "Lnet/minecraft/world/level/chunk/ChunkAccess;getSection(I)Lnet/minecraft/world/level/chunk/LevelChunkSection;",
                      ordinal = 0),
              to =
                  @At(
                      value = "INVOKE",
                      target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;selectCellYZ(II)V")),
      constant = @Constant(intValue = 0, expandZeroConditions = Constant.Condition.LESS_THAN_ZERO))
  private int descentHorizons$stop(
      int zero,
      Blender blender,
      StructureManager manager,
      RandomState random,
      ChunkAccess chunk,
      int first,
      int count) {
    return manager instanceof DistantWork.Structures
            && DistantWork.temporary(chunk)
            && ((NoiseBasedChunkGenerator) (Object) this).getBiomeSource() instanceof Strata
        ? Math.max(0, -first)
        : zero;
  }

  // Keep a one-section halo for the fuzzy biome boundary near Y zero.
  @WrapOperation(
      method = "doCreateBiomes",
      require = 0,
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
      @Local(argsOnly = true) StructureManager manager) {
    if (!(manager instanceof DistantWork.Structures)
        || !DistantWork.temporary(chunk)
        || !(((NoiseBasedChunkGenerator) (Object) this).getBiomeSource() instanceof Strata)) {
      original.call(chunk, resolver, sampler);
      return;
    }
    int qx = chunk.getPos().x * 4, qz = chunk.getPos().z * 4;
    for (int sy = -1; sy < chunk.getMaxSection(); sy++)
      chunk
          .getSection(chunk.getSectionIndexFromSectionY(sy))
          .fillBiomesFromNoise(resolver, sampler, qx, sy * 4, qz);
  }
}
