package terra.mixin;

import terra.DeepSections;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Secondary lookups on the live light writer only. Vanilla keeps its two recent
// entries. Read-only maps are published separately and never share these arrays.
@Mixin(DataLayerStorageMap.class)
abstract class LightLookupMixin implements DeepSections.LightWriter {
  @Shadow private boolean cacheEnabled;
  @Unique private long[] terra$keys;
  @Unique private DataLayer[] terra$values;

  public void terra$enableLookups() {
    if (cacheEnabled && terra$values == null) {
      terra$keys = new long[32];
      terra$values = new DataLayer[32];
    }
  }

  @Unique
  private static int terra$slot(long k) {
    return ((int) k + 7 * (int) (k >> 20) + 13 * (int) (k >> 42)) & 31;
  }

  @Redirect(
      method = "getLayer",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;get(J)Ljava/lang/Object;"),
      require = 0)
  private Object terra$get(Long2ObjectOpenHashMap<DataLayer> map, long k) {
    if (!cacheEnabled || terra$values == null) return map.get(k);
    int i = terra$slot(k);
    DataLayer v = terra$values[i];
    if (v != null && terra$keys[i] == k) return v;
    v = map.get(k);
    terra$values[i] = v;
    terra$keys[i] = k;
    return v;
  }

  @Inject(
      method = {"clearCache", "disableCache"},
      at = @At("HEAD"))
  private void terra$reset(CallbackInfo ci) {
    if (terra$values != null) java.util.Arrays.fill(terra$values, null);
  }

  @Inject(method = "setLayer", at = @At("HEAD"))
  private void terra$set(long k, DataLayer v, CallbackInfo ci) {
    if (terra$values != null) terra$values[terra$slot(k)] = null;
  }

  @Inject(method = "removeLayer", at = @At("HEAD"))
  private void terra$remove(long k, CallbackInfoReturnable<DataLayer> ci) {
    if (terra$values != null) terra$values[terra$slot(k)] = null;
  }
}
