package descent.mixin;

import descent.Strata;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.levelgen.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Adapt the world-local router before the seed is bound. Keep the registry and saved settings
 * intact.
 */
@Mixin(ChunkMap.class)
abstract class LargeOceanMixin {
  @Redirect(
      method = "<init>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/levelgen/NoiseBasedChunkGenerator;generatorSettings()Lnet/minecraft/core/Holder;"))
  private Holder<NoiseGeneratorSettings> descent$continents(NoiseBasedChunkGenerator gen) {
    var settings = gen.generatorSettings();
    if (!(gen.getBiomeSource() instanceof Strata source) || source.oceanShape.isEmpty())
      return settings;
    return Holder.direct(source.oceanSettings(settings.value()));
  }
}
