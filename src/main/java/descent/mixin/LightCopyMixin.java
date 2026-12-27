package descent.mixin;

import descent.LightColumns;
import it.unimi.dsi.fastutil.longs.*;
import net.minecraft.world.level.chunk.DataLayer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(
    targets = {
      "net.minecraft.world.level.lighting.BlockLightSectionStorage$BlockDataLayerStorageMap",
      "net.minecraft.world.level.lighting.SkyLightSectionStorage$SkyDataLayerStorageMap"
    })
abstract class LightCopyMixin implements LightColumns.Source {
  @Unique private LongSet descent$changed;
  @Unique private LightColumns descent$columns;

  public void descent$changes(LongSet changes) {
    descent$changed = changes;
  }

  // Leave the much smaller sky height map and vanilla's copy-on-write light values untouched.
  @Redirect(
      method = "copy",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;clone()Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;"),
      require = 0)
  private Long2ObjectOpenHashMap<DataLayer> descent$copy(Long2ObjectOpenHashMap<DataLayer> live) {
    if (descent$changed == null || live.getClass() != Long2ObjectOpenHashMap.class)
      return live.clone();
    if (descent$columns == null) descent$columns = new LightColumns();
    return descent$columns.publish(live, descent$changed);
  }
}
