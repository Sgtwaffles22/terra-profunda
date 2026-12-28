package descent.mixin;

import descent.*;
import java.util.Optional;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
abstract class ImportedStructureMixin {
  @Shadow
  protected abstract Optional<GenerationStub> findGenerationPoint(GenerationContext ctx);

  // Run before the normal biome test, which otherwise samples the old Nether height.
  @Inject(method = "findValidGenerationPoint", at = @At("HEAD"), cancellable = true)
  private void descent$adapt(
      GenerationContext ctx, CallbackInfoReturnable<Optional<GenerationStub>> cir) {
    if (!(ctx.biomeSource() instanceof Strata source)
        || !descent.Depth.supported(ctx.heightAccessor().getMinBuildHeight())) return;
    var rule = source.rule((Structure) (Object) this);
    if (rule == null) return;
    // Some mods test the biome while assembling at their native (positive) Y.
    // Defer that predicate until the candidate has an actual underground anchor.
    var assembly =
        new GenerationContext(
            ctx.registryAccess(),
            ctx.chunkGenerator(),
            ctx.biomeSource(),
            ctx.randomState(),
            ctx.structureTemplateManager(),
            ctx.random(),
            ctx.seed(),
            ctx.chunkPos(),
            ctx.heightAccessor(),
            ignored -> true);
    cir.setReturnValue(
        findGenerationPoint(assembly)
            .flatMap(stub -> StructureBridge.move((Structure) (Object) this, ctx, rule, stub)));
  }

  @Inject(method = "findValidGenerationPoint", at = @At("RETURN"), cancellable = true)
  private void descent$bed(
      GenerationContext ctx, CallbackInfoReturnable<Optional<GenerationStub>> result) {
    if (ctx.biomeSource() instanceof Strata source
        && source.hadal
        && ctx.heightAccessor().getMinBuildHeight() == Depth.BEYOND
        && result.getReturnValue().isPresent())
      result.setReturnValue(
          HadalStructures.place((Structure) (Object) this, ctx, result.getReturnValue().get()));
  }
}
