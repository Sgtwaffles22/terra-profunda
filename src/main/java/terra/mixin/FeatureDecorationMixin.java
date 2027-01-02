package terra.mixin;

import terra.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.StructureSet.StructureSelectionEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkGenerator.class)
abstract class FeatureDecorationMixin {
  // Only the DH structure manager can request these shortcuts. Keep surface
  // structures and mineshafts that can break the surface in the Badlands.
  @Inject(method = "tryGenerateStructure", at = @At("HEAD"), cancellable = true)
  private void terra$skipHidden(
      StructureSelectionEntry entry,
      StructureManager manager,
      net.minecraft.core.RegistryAccess registry,
      net.minecraft.world.level.levelgen.RandomState random,
      net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager
          templates,
      long seed,
      ChunkAccess chunk,
      ChunkPos pos,
      net.minecraft.core.SectionPos section,
      CallbackInfoReturnable<Boolean> result) {
    if (!(manager instanceof DistantWork.Structures)
        || !DistantWork.temporary(chunk)
        || !(((ChunkGenerator) (Object) this).getBiomeSource() instanceof Strata source)) return;
    var key = entry.structure();
    if (key.is(BuiltinStructures.FORTRESS)
        || key.is(BuiltinStructures.BASTION_REMNANT)
        || key.is(BuiltinStructures.ANCIENT_CITY)
        || key.is(BuiltinStructures.TRIAL_CHAMBERS)
        || key.is(BuiltinStructures.STRONGHOLD)
        || source.rule(key.value()) != null) result.setReturnValue(false);
  }

  @Inject(method = "applyBiomeDecoration", at = @At("HEAD"))
  private void terra$support(
      WorldGenLevel world, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
    if (world instanceof WorldGenRegion region && !(region instanceof DistantWork.Region)) {
      if (((ChunkGenerator) (Object) this).getBiomeSource() instanceof Strata source)
        SurfaceOpenings.place(region, chunk, structures, source);
      Support.finish(region, chunk);
      var generator = (ChunkGenerator) (Object) this;
      if (generator.getBiomeSource() instanceof Strata source
          && Depth.supported(chunk.getMinBuildHeight()))
        DeepOres.decorate(region, generator, chunk, source);
    }
  }

  // The donor biome might be absent from a chunk made up entirely of custom caves.
  // Schedule each adapted feature once even there, without changing the global biome registry.
  @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
  private void terra$decorate(
      WorldGenLevel world, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
    if (world instanceof WorldGenRegion region) {
      var generator = (ChunkGenerator) (Object) this;
      FeatureBridge.decorate(region, generator, chunk);
      if (generator.getBiomeSource() instanceof Strata source)
        HadalOcean.iceCore(chunk, region.getSeed(), source);
    }
  }
}
