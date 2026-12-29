package descent.mixin;

import descent.DeepSections;
import java.lang.invoke.*;
import net.minecraft.core.IdMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Inject after Lithium's optional pack overwrite. Only compact contiguous
// 4-bit local palettes here and delegate other layouts to the original codec.
@Mixin(value = PalettedContainer.class, priority = 900)
abstract class DeepPaletteMixin implements DeepSections.Source {
  @Shadow
  public abstract void acquire();

  @Shadow
  public abstract void release();

  // Data is package-private in the mapped compiler JAR. Resolve once from
  // inside the container class and use its volatile read for every lookup.
  @Unique private static final MethodHandle descent$getData = descent$getter();

  @Unique
  private static MethodHandle descent$getter() {
    try {
      return MethodHandles.lookup()
          .unreflectGetter(PalettedContainer.class.getDeclaredField("data"))
          .asType(MethodType.methodType(Object.class, PalettedContainer.class));
    } catch (ReflectiveOperationException e) {
      return null;
    }
  }

  public DeepSections.View descent$current() {
    if (descent$getData == null) return null;
    try {
      Object data = descent$getData.invokeExact((PalettedContainer) (Object) this);
      return data instanceof DeepSections.View v ? v : null;
    } catch (Throwable e) {
      throw new IllegalStateException(e);
    }
  }

  @Inject(method = "pack", at = @At("HEAD"), cancellable = true)
  private void descent$pack(
      IdMap<?> ids,
      PalettedContainer.Strategy strategy,
      CallbackInfoReturnable<PalettedContainerRO.PackedData<?>> ci) {
    if (strategy != PalettedContainer.Strategy.SECTION_STATES
        || ids != Block.BLOCK_STATE_REGISTRY
        || !Boolean.TRUE.equals(DeepSections.SAVING.get())) return;
    acquire();
    try {
      var packed = DeepSections.pack(descent$current());
      if (packed != null) ci.setReturnValue(packed);
    } finally {
      release();
    }
  }
}
