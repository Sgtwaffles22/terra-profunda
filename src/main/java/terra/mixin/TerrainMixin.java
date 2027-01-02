package terra.mixin;

import terra.*;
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
  public Aquifer.FluidPicker terra$waterlineFluids() {
    return globalFluidPicker.get();
  }

  @Inject(
      method =
          "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
      at = @At("HEAD"))
  private void stableSurface(
      WorldGenRegion region,
      StructureManager structures,
      RandomState random,
      ChunkAccess c,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
    if (Depth.supported(c.getMinBuildHeight()))
      HighlandSupport.clean(c, (NoiseBasedChunkGenerator) (Object) this, random);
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
    if (terra.Depth.supported(c.getMinBuildHeight())
        && ((NoiseBasedChunkGenerator) (Object) this).getBiomeSource() instanceof Strata source) {
      if (region instanceof DistantWork.Region && DistantWork.temporary(c)) {
        // DH's FEATURES pipeline runs buildSurface, but skips applyCarvers.
        // Include the full water column and seabed without creating gameplay features.
        if (source.hadal) {
          terrahorizons.Shoreline.carve(
              (NoiseBasedChunkGenerator) (Object) this, region, random, c);
          HadalOcean.carve(c, random, source, (NoiseBasedChunkGenerator) (Object) this, true);
          if (source.ascension) source.mountains.build(c, (NoiseBasedChunkGenerator) (Object) this, random, true);
        }
        return;
      }
      long t = ServerWork.LOG ? System.nanoTime() : 0;
      Terrain.build(c, region.getSeed(), structures, region, source);
      if (ServerWork.LOG) ServerWork.stage(0, System.nanoTime()-t);
    }
  }

  // When raised rock clears the entire noise span the vanilla column cannot win.
  // Keep clipped queries and custom noise settings on the ordinary path.
  @Inject(method = "getBaseHeight", at = @At("HEAD"), cancellable = true)
  private void highSummit(
      int x,
      int z,
      Heightmap.Types type,
      net.minecraft.world.level.LevelHeightAccessor level,
      RandomState state,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> result) {
    var generator = (NoiseBasedChunkGenerator) (Object) this;
    if (!(generator.getBiomeSource() instanceof Strata s)
        || !s.ascension
        || level.getMaxBuildHeight() != s.mountains.ceiling
        || level.getMinBuildHeight() != Depth.BEYOND) return;
    var cache = s.mountains.naturalValleys ? ValleyHeights.forWorker(generator, state) : null;
    if (cache != null) {
      int prior = cache.get(x, z, type);
      if (prior != ValleyHeights.MISS) {
        result.setReturnValue(prior);
        return;
      }
    }
    var noise = generator.generatorSettings().value().noiseSettings();
    var p = s.mountains.profile(state.sampler(), x, z);
    if (p.bed() >= 320
        && p.bed() == p.surface()
        && p.bed() >= noise.minY() + noise.height()
        && !s.mountains.valleyWater(generator, state, x, z)) {
      if (cache != null) cache.put(x, z, type, p.bed() + 1);
      result.setReturnValue(p.bed() + 1);
    }
  }

  @Inject(method = "getBaseHeight", at = @At("RETURN"), cancellable = true)
  private void ascentHeight(
      int x,
      int z,
      Heightmap.Types type,
      net.minecraft.world.level.LevelHeightAccessor level,
      RandomState state,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> result) {
    var terrain = (NoiseBasedChunkGenerator) (Object) this;
    if (!(terrain.getBiomeSource() instanceof Strata s)) return;
    var cache =
        s.ascension
                && s.mountains.naturalValleys
                && level.getMinBuildHeight() == Depth.BEYOND
                && level.getMaxBuildHeight() == s.mountains.ceiling
            ? ValleyHeights.forWorker(terrain, state)
            : null;
    int y = result.getReturnValueI(), top = Integer.MIN_VALUE;
    if (s.ascension && level.getMaxBuildHeight() == s.mountains.ceiling) {
      var p = s.mountains.terrainProfile(terrain, state, x, z);
      if (p.inlet() && y > 63) {
        int h =
            type.isOpaque().test(net.minecraft.world.level.block.Blocks.WATER.defaultBlockState())
                ? 63
                : p.bed() + 1;
        if (cache != null) cache.put(x, z, type, h);
        result.setReturnValue(h);
        return;
      }
      if (p.surface() > 63 || p.outlet()) {
        if (!p.island() && y <= 63 && s.mountains.openWater(terrain, state, x, z)) {
          if (cache != null) cache.put(x, z, type, y);
          return;
        }
        top =
            1
                + (type.isOpaque()
                        .test(net.minecraft.world.level.block.Blocks.WATER.defaultBlockState())
                    ? p.surface()
                    : p.bed());
        // Removing an isolated native cap can only lower the base.
        if (top >= y || p.outlet()) {
          if (cache != null) cache.put(x, z, type, top);
          result.setReturnValue(top);
          return;
        }
      }
    }
    if (level.getMinBuildHeight() == Depth.BEYOND && level.getMaxBuildHeight() >= 320) {
      int fixed = Math.max(top, HighlandSupport.corrected(terrain, state, x, z, y, type));
      if (cache != null) cache.put(x, z, type, fixed);
      if (fixed != y) result.setReturnValue(fixed);
    }
  }

  @Inject(method = "getBaseColumn", at = @At("RETURN"), cancellable = true)
  private void ascentColumn(
      int x,
      int z,
      net.minecraft.world.level.LevelHeightAccessor level,
      RandomState state,
      org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<
              net.minecraft.world.level.NoiseColumn>
          result) {
    var terrain = (NoiseBasedChunkGenerator) (Object) this;
    if (level.getMinBuildHeight() == Depth.BEYOND && level.getMaxBuildHeight() >= 320)
      HighlandSupport.cleanColumn(terrain, state, x, z, result.getReturnValue());
    if (terrain.getBiomeSource() instanceof Strata s
        && s.ascension
        && level.getMaxBuildHeight() == s.mountains.ceiling)
      result.setReturnValue(s.mountains.column(result.getReturnValue(), terrain, state, x, z));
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
      long t = ServerWork.LOG ? System.nanoTime() : 0;
      HadalOcean.carve(c, random, source, (NoiseBasedChunkGenerator) (Object) this, false);
      if (ServerWork.LOG) {
        long end = System.nanoTime();
        ServerWork.stage(2, end-t);
        t = end;
      }
      if (source.ascension) source.mountains.build(c, (NoiseBasedChunkGenerator) (Object) this, random, false);
      if (ServerWork.LOG && source.ascension) ServerWork.stage(4, System.nanoTime()-t);
      HadalStructures.finish(c, structures, random.sampler());
    }
  }
}
