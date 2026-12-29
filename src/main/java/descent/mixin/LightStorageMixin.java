package descent.mixin;

import descent.LightColumns;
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
  private DataLayerStorageMap<?> descent$publish(DataLayerStorageMap<?> live) {
    if (!LightColumns.ENABLED
        || !(live instanceof LightColumns.Source source)
        || !(chunkSource.getLevel() instanceof Level level)
        || level.dimension() != Level.OVERWORLD
        || !descent.Depth.matches(level)) return live.copy();
    if (descent.DeepSections.ENABLED && live instanceof descent.DeepSections.LightWriter writer)
      writer.descent$enableLookups();
    source.descent$changes(changedSections);
    try {
      return live.copy();
    } finally {
      source.descent$changes(null);
    }
  }
}
