package descent.mixin;

import descent.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class TerrainMixin implements WaterlineCell.Source {
  @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
  private java.util.function.Supplier<Aquifer.FluidPicker> globalFluidPicker;

  @Override
  public Aquifer.FluidPicker descent$waterlineFluids() {
    return globalFluidPicker.get();
  }

  @Inject(
      method =
          "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
      at = @At("RETURN"))
  private void deeper(
      WorldGenRegion region,
      StructureManager structures,
      RandomState random,
      ChunkAccess c,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
    if (descent.Depth.supported(c.getMinBuildHeight())
        && ((NoiseBasedChunkGenerator) (Object) this).getBiomeSource() instanceof Strata source) {
      if (region instanceof DistantWork.Region && DistantWork.temporary(c)) {
        // DH's FEATURES pipeline runs buildSurface, but skips applyCarvers.
        // Include the full water column and seabed without creating gameplay features.
        if (source.hadal) {
          descenthorizons.Shoreline.carve(
              (NoiseBasedChunkGenerator) (Object) this, region, random, c);
          HadalOcean.carve(c, random, source, (NoiseBasedChunkGenerator) (Object) this, true);
        }
        return;
      }
      Terrain.build(c, region.getSeed(), structures, region, source);
    }
  }

  @Inject(method = "applyCarvers", at = @At("RETURN"))
  private void oceans(
      WorldGenRegion region,
      long seed,
      RandomState random,
      net.minecraft.world.level.biome.BiomeManager biomes,
      StructureManager structures,
      ChunkAccess c,
      GenerationStep.Carving step,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
    if (region instanceof DistantWork.Region && DistantWork.temporary(c)) return;
    if (step == GenerationStep.Carving.AIR
        && c.getMinBuildHeight() == Depth.BEYOND
        && ((NoiseBasedChunkGenerator) (Object) this).getBiomeSource() instanceof Strata source
        && source.hadal) {
      HadalOcean.carve(c, random, source, (NoiseBasedChunkGenerator) (Object) this, false);
      HadalStructures.finish(c, structures, random.sampler());
    }
  }
}
