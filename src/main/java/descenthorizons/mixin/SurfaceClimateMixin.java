package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import descenthorizons.SurfaceSamples;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Reuse the climate only. Keep the vanilla search order and its tie-breaking on every lookup. */
@Mixin(MultiNoiseBiomeSource.class)
abstract class SurfaceClimateMixin {
  @WrapOperation(
      method =
          "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/biome/Climate$Sampler;sample(III)Lnet/minecraft/world/level/biome/Climate$TargetPoint;"),
      require = 0)
  private Climate.TargetPoint descentHorizons$sample(
      Climate.Sampler sampler, int x, int y, int z, Operation<Climate.TargetPoint> original) {
    return SurfaceSamples.sample(sampler, x, y, z, original);
  }
}
