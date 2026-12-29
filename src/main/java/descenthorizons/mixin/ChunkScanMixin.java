package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import descenthorizons.SurfaceColumns;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ChunkWrapper_neoforge.class, remap = false)
abstract class ChunkScanMixin implements SurfaceColumns.Scan {
  @Shadow private int minNonEmptyHeight;
  @Unique private boolean descentHorizons$bounded;

  @Override
  public boolean descentHorizons$bounded() {
    return descentHorizons$bounded;
  }

  // All DH copies go through this constructor. This one bound is shared by heightmaps,
  // block/biome hashes, light propagation and LodDataBuilder, including its first top read.
  @Inject(method = "<init>", at = @At("RETURN"))
  private void descentHorizons$limit(ChunkAccess chunk, ILevelWrapper level, CallbackInfo ci) {
    if (SurfaceColumns.enabled(level)) {
      descentHorizons$bounded = true;
      minNonEmptyHeight = 0;
    }
  }

  @ModifyReturnValue(method = {"getMaxNonEmptyHeight", "getNonAirHeightMapValue",
      "getLightBlockingHeightMapValue", "getSolidHeightMapValue"}, at = @At("RETURN"))
  private int descentHorizons$top(int top) {
    return descentHorizons$bounded ? Math.max(0, top) : top;
  }

  // The stock helper enumerates every section, independently of DH's heightmaps.
  // Retain NeoForge's dynamic light predicate within the visible sections only.
  @WrapOperation(method = "getWorldBlockLightPosList", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/level/chunk/ChunkAccess;findBlockLightSources(Ljava/util/function/BiConsumer;)V"))
  private void descentHorizons$lights(ChunkAccess chunk, BiConsumer<BlockPos, BlockState> emit,
      Operation<Void> original) {
    if (!descentHorizons$bounded) {
      original.call(chunk, emit);
      return;
    }
    var pos = new BlockPos.MutableBlockPos();
    int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
    for (int sy = 0; sy < chunk.getMaxSection(); sy++) {
      var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
      if (section == null || section.hasOnlyAir() || !section.maybeHas(s ->
          s.hasDynamicLightEmission() || s.getLightEmission(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) != 0))
        continue;
      for (int y = 0; y < 16; y++)
        for (int z = 0; z < 16; z++)
          for (int x = 0; x < 16; x++) {
            var state = section.getBlockState(x, y, z);
            pos.set(x0 + x, (sy << 4) + y, z0 + z);
            if (state.getLightEmission(chunk, pos) != 0) emit.accept(pos, state);
          }
    }
  }
}
