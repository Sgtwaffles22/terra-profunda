package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.roughSurface.height.DhRoughSurfaceDensitySampler_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.roughSurface.height.DhRoughSurfaceHeightFinder_neoforge;
import descent.Depth;
import descent.Strata;
import descenthorizons.Heights;
import net.minecraft.core.HolderGetter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DhRoughSurfaceHeightFinder_neoforge.class, remap = false)
abstract class HeightMixin {
  @Shadow @Final public boolean usingCavelessDensity;
  @Unique private Heights descentHorizons$table;
  @Unique private DhRoughSurfaceDensitySampler_neoforge descentHorizons$coast;
  @Unique private int descentHorizons$sea;
  @Unique private NoiseBasedChunkGenerator descentHorizons$generator;
  @Unique private RandomState descentHorizons$state;

  // ChunkMap applies the selected ocean shape when it binds the world's seed. DH builds
  // its fast candidates separately from the registry. Repeat the world-local substitution
  // after DH inserts each candidate, before it verifies the candidate against real heights.
  @WrapOperation(
      method = "createCavelessSamplerCandidates",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/RandomState;create(Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;Lnet/minecraft/core/HolderGetter;J)Lnet/minecraft/world/level/levelgen/RandomState;"))
  private static RandomState descentHorizons$matchOcean(
      NoiseGeneratorSettings candidate,
      HolderGetter<NormalNoise.NoiseParameters> noises,
      long seed,
      Operation<RandomState> original,
      @Local(argsOnly = true) ServerLevel level) {
    if (Level.OVERWORLD.equals(level.dimension())
        && Depth.matches(level)
        && level.getChunkSource().getGenerator().getBiomeSource() instanceof Strata source
        && source.oceanShape.isPresent()) {
      candidate = source.oceanSettings(candidate);
    }
    return original.call(candidate, noises, seed);
  }

  // Key exact lookups by the unmodified range DH chose for this finder.
  @Inject(method = "<init>", at = @At("RETURN"))
  private void descentHorizons$init(
      ServerLevel level, RandomState state, int min, int max, CallbackInfo ci) {
    if (level != null
        && Level.OVERWORLD.equals(level.dimension())
        && Depth.supported(level.getMinBuildHeight())
        && Depth.matches(level)) {
      descentHorizons$table = Heights.shared(level, state, min, max, usingCavelessDensity);
      if (level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator
          && generator.getBiomeSource() instanceof Strata source
          && source.hadal
          && state == level.getChunkSource().randomState()
          && generator.generatorSettings().value().noiseSettings().getCellHeight() == 8
          && generator.generatorSettings().value().noiseSettings().getCellWidth() == 4
          && (generator.getSeaLevel() & 7) == 7) {
        descentHorizons$coast =
            new DhRoughSurfaceDensitySampler_neoforge(state, state.router().finalDensity());
        descentHorizons$sea = generator.getSeaLevel();
        if (source.flatOceans
            && source.options.depth() != 0
            && min < 62
            && max > descent.OceanIslet.maxTop(source) + 1) {
          descentHorizons$generator = generator;
          descentHorizons$state = state;
        }
      }
    }
  }

  @Inject(method = "createThreadLocal", at = @At("RETURN"))
  private void descentHorizons$begin(CallbackInfo ci) {
    if (descentHorizons$coast != null) descentHorizons$coast.createThreadLocal();
  }

  @Inject(method = "removeThreadLocal", at = @At("HEAD"))
  private void descentHorizons$finish(CallbackInfo ci) {
    if (descentHorizons$coast != null) descentHorizons$coast.removeThreadLocal();
  }

  // Only the public lookup. Leave DH's internal density validation and choice of sampler intact.
  @WrapMethod(method = "findYAboveSurface(II)I", remap = false)
  private int descentHorizons$lookup(int x, int z, Operation<Integer> original) {
    var table = descentHorizons$table;
    if (table == null) return original.call(x, z);
    int y = table.get(x, z);
    if (y != Heights.MISS) return y;
    y = original.call(x, z);
    // DH estimates a rough height using caveless density. At the sea transition
    // that can move the shore by a whole cell. Check the seeded terrain density
    // at the two ends of the enclosing vertical cell, only on grid nodes.
    int sea = descentHorizons$sea;
    if (descentHorizons$coast != null && ((x | z) & 3) == 0 && y >= sea - 2 && y <= sea + 1) {
      double lo = descentHorizons$coast.sampleValue(x, sea - 7, z);
      double hi = descentHorizons$coast.sampleValue(x, sea + 1, z);
      if (lo > 0 && hi < 0) {
        int estimate = sea - 7 + (int) Math.ceil(8 * lo / (lo - hi));
        if (Math.abs(estimate - y) <= 2) y = estimate;
      }
    }
    // Suppress a rough dry cap only when native terrain confirms that
    // entire island will be flooded. Use a submerged height in DH's range.
    if (descentHorizons$generator != null
        && y >= 63
        && y
            <= descent.OceanIslet.maxTop((Strata) descentHorizons$generator.getBiomeSource()) + 1) {
      var source = (Strata) descentHorizons$generator.getBiomeSource();
      var climate = descentHorizons$state.sampler();
      if (descent.OceanIslet.oceanAt(descentHorizons$generator, descentHorizons$state, x, z)
          && descent.OceanIslet.remove(
              descentHorizons$generator,
              descentHorizons$state,
              source,
              x,
              z,
              y - 1,
              descent.HadalOcean.seabed(climate, x, z, source))) y = 61;
    }
    table.put(x, z, y);
    return y;
  }
}
