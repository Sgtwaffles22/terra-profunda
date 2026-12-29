package descent.mixin;

import descent.DeepSections;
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
  @Unique private long[] descent$keys;
  @Unique private DataLayer[] descent$values;

  public void descent$enableLookups() {
    if (cacheEnabled && descent$values == null) {
      descent$keys = new long[32];
      descent$values = new DataLayer[32];
    }
  }

  @Unique
  private static int descent$slot(long k) {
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
  private Object descent$get(Long2ObjectOpenHashMap<DataLayer> map, long k) {
    if (!cacheEnabled || descent$values == null) return map.get(k);
    int i = descent$slot(k);
    DataLayer v = descent$values[i];
    if (v != null && descent$keys[i] == k) return v;
    v = map.get(k);
    descent$values[i] = v;
    descent$keys[i] = k;
    return v;
  }

  @Inject(
      method = {"clearCache", "disableCache"},
      at = @At("HEAD"))
  private void descent$reset(CallbackInfo ci) {
    if (descent$values != null) java.util.Arrays.fill(descent$values, null);
  }

  @Inject(method = "setLayer", at = @At("HEAD"))
  private void descent$set(long k, DataLayer v, CallbackInfo ci) {
    if (descent$values != null) descent$values[descent$slot(k)] = null;
  }

  @Inject(method = "removeLayer", at = @At("HEAD"))
  private void descent$remove(long k, CallbackInfoReturnable<DataLayer> ci) {
    if (descent$values != null) descent$values[descent$slot(k)] = null;
  }
}
