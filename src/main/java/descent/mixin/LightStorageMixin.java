package descent.mixin;

import descent.LightColumns;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.lighting.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LayerLightSectionStorage.class)
abstract class LightStorageMixin {
  @Shadow @Final protected LongSet changedSections;
  @Shadow @Final protected LightChunkGetter chunkSource;

  @Unique
  private static final ResourceKey<DimensionType> descent$deep =
      ResourceKey.create(Registries.DIMENSION_TYPE, ResourceLocation.parse("descent:deep"));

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
        || !level.dimensionTypeRegistration().is(descent$deep)) return live.copy();
    source.descent$changes(changedSections);
    try {
      return live.copy();
    } finally {
      source.descent$changes(null);
    }
  }
}
