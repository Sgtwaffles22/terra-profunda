package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.roughSurface.height.DhRoughSurfaceHeightFinder_neoforge;
import descenthorizons.Heights;
import descenthorizons.SurfaceColumns;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DhRoughSurfaceHeightFinder_neoforge.class, remap = false)
abstract class HeightMixin {
  @Shadow @Final public boolean usingCavelessDensity;
  @Unique private Heights descentHorizons$table;

  // Apply before DH validates its density samplers, including the fallback path.
  @ModifyVariable(method = "<init>", at = @At("HEAD"), argsOnly = true, index = 3)
  private static int descentHorizons$minimum(int min, @Local(argsOnly = true) ServerLevel level) {
    return SurfaceColumns.enabled(level) ? Math.max(0, min) : min;
  }

  @Inject(method = "<init>", at = @At("RETURN"))
  private void descentHorizons$init(
      ServerLevel level, RandomState state, int min, int max, CallbackInfo ci) {
    if (SurfaceColumns.enabled(level))
      descentHorizons$table = Heights.shared(level, state, min, max, usingCavelessDensity);
  }

  // Only the public lookup. Leave DH's internal density validation and choice of sampler intact.
  @WrapMethod(method = "findYAboveSurface(II)I", remap = false)
  private int descentHorizons$lookup(int x, int z, Operation<Integer> original) {
    var table = descentHorizons$table;
    if (table == null) return original.call(x, z);
    int y = table.get(x, z);
    if (y != Heights.MISS) return y;
    y = original.call(x, z);
    table.put(x, z, y);
    return y;
  }
}
