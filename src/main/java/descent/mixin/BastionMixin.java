package descent.mixin;

import descent.NetherComplexes;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(JigsawStructure.class)
abstract class BastionMixin {
  // Set the anchor before jigsaw assembly so every junction uses the actual world height.
  @ModifyVariable(method = "findGenerationPoint", at = @At("STORE"), ordinal = 0)
  private int descent$bastionHeight(int original, GenerationContext ctx) {
    return NetherComplexes.applies(ctx, this, BuiltinStructures.BASTION_REMNANT)
        ? NetherComplexes.height(ctx)
        : original;
  }
}
