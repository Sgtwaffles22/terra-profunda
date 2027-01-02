package terra.mixin;

import terra.RenderSnapshots;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Client only. Both checked and unchecked block changes go through the two-index
// private methods. Packet reads can replace the whole section without using them.
@Mixin(PalettedContainer.class)
abstract class PaletteSnapshotMixin implements RenderSnapshots.Source, terra.OceanMask.Tracker {
  @Unique private int terra$waterVersion;

  public int terra$waterRevision() {
    if (terra$waterVersion == 0) terra$waterVersion = 1;
    return terra$waterVersion;
  }

  @Unique private volatile RenderSnapshots.Entry terra$entry;

  public RenderSnapshots.Entry terra$snapshot() {
    return terra$entry;
  }

  public void terra$remember(RenderSnapshots.Entry entry) {
    terra$entry = entry;
  }

  @Inject(
      method = {"getAndSet(ILjava/lang/Object;)Ljava/lang/Object;", "onResize"},
      at = @At("RETURN"))
  private void terra$change(CallbackInfoReturnable<?> ci) {
    if (terra$waterVersion != 0) terra$waterVersion++;
    if (terra$entry != null) terra$entry = null;
  }

  @Inject(
      method = {"set(ILjava/lang/Object;)V", "read"},
      at = @At("RETURN"))
  private void terra$replace(CallbackInfo ci) {
    if (terra$waterVersion != 0) terra$waterVersion++;
    if (terra$entry != null) terra$entry = null;
  }
}
