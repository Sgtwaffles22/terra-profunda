package terra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import terra.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(NaturalSpawner.class)
abstract class SpawnBiomeMixin {
  @WrapOperation(
      method = {"getRandomSpawnMobAt", "mobsAt"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"),
      require = 0)
  private static Holder<Biome> terra$uniform(
      ServerLevel level, BlockPos pos, Operation<Holder<Biome>> original) {
    var biome = DeepSections.uniform(level, pos);
    return biome != null ? biome : original.call(level, pos);
  }
}
