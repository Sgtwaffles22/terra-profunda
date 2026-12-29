package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import descent.DistantWork;
import descenthorizons.SurfaceSamples;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.SurfaceSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Skip the empty tail of Minecraft's surface-rule loop only for DH's temporary terrain. */
@Mixin(SurfaceSystem.class)
abstract class SurfaceAirMixin {
  @Inject(method = "buildSurface", at = @At("HEAD"))
  private void descentHorizons$checkSurface(
      CallbackInfo ci,
      @Local(argsOnly = true) ChunkAccess chunk,
      @Share("dhScratchSurface") LocalRef<ChunkAccess> scratch) {
    if (chunk.getClass() == ProtoChunk.class
        && DistantWork.temporary(chunk)
        && SurfaceSamples.active(chunk)) {
      scratch.set(chunk);
    }
  }

  @ModifyExpressionValue(
      method = "buildSurface",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/world/level/chunk/ChunkAccess;getMinBuildHeight()I"),
      require = 0)
  private int descentHorizons$skipTrailingAir(
      int original, @Share("dhScratchSurface") LocalRef<ChunkAccess> scratch) {
    var chunk = scratch.get();
    if (chunk == null || original != chunk.getMinBuildHeight()) return original;

    // Recheck after each column's badlands extension. ProtoChunk uses this same air test.
    // Keep the first occupied section whole, including the rule loop's one-block lookahead.
    var sections = chunk.getSections();
    for (int i = 0; i < sections.length; i++) {
      if (sections[i] == null) return original;
      if (!sections[i].hasOnlyAir()) return original + i * 16;
    }
    return original;
  }
}
