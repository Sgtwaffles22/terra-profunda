package terra.mixin;

import terra.LightColumns;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LayerLightSectionStorage.class)
abstract class LightStorageMixin {
  @Shadow @Final protected LongSet changedSections;
  @Shadow @Final protected LightChunkGetter chunkSource;

  @Redirect(
      method = "swapSectionMap",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/lighting/DataLayerStorageMap;copy()Lnet/minecraft/world/level/lighting/DataLayerStorageMap;"),
      require = 0)
  private DataLayerStorageMap<?> terra$publish(DataLayerStorageMap<?> live) {
    if (!LightColumns.ENABLED
        || !(live instanceof LightColumns.Source source)
        || !(chunkSource.getLevel() instanceof Level level)
        || level.dimension() != Level.OVERWORLD
        || !terra.Depth.matches(level)) return live.copy();
    if (terra.DeepSections.ENABLED && live instanceof terra.DeepSections.LightWriter writer)
      writer.terra$enableLookups();
    source.terra$changes(changedSections);
    try {
      return live.copy();
    } finally {
      source.terra$changes(null);
    }
  }
}
