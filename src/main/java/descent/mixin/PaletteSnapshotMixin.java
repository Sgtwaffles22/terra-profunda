package descent.mixin;

import descent.RenderSnapshots;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Client only. Both checked and unchecked block changes go through the two-index
// private methods. Packet reads can replace the whole section without using them.
@Mixin(PalettedContainer.class)
abstract class PaletteSnapshotMixin implements RenderSnapshots.Source, descent.OceanMask.Tracker {
  @Unique private int descent$waterVersion;

  public int descent$waterRevision() {
    if (descent$waterVersion == 0) descent$waterVersion = 1;
    return descent$waterVersion;
  }

  @Unique private volatile RenderSnapshots.Entry descent$entry;

  public RenderSnapshots.Entry descent$snapshot() {
    return descent$entry;
  }

  public void descent$remember(RenderSnapshots.Entry entry) {
    descent$entry = entry;
  }

  @Inject(
      method = {"getAndSet(ILjava/lang/Object;)Ljava/lang/Object;", "onResize"},
      at = @At("RETURN"))
  private void descent$change(CallbackInfoReturnable<?> ci) {
    if (descent$waterVersion != 0) descent$waterVersion++;
    if (descent$entry != null) descent$entry = null;
  }

  @Inject(
      method = {"set(ILjava/lang/Object;)V", "read"},
      at = @At("RETURN"))
  private void descent$replace(CallbackInfo ci) {
    if (descent$waterVersion != 0) descent$waterVersion++;
    if (descent$entry != null) descent$entry = null;
  }
}
