package descent.mixin;

import descent.Support;
import descent.SurfaceOpenings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProtoChunk.class)
abstract class GeneratedBlocksMixin implements Support.Owner, SurfaceOpenings.Owner {
  @Unique private SurfaceOpenings.Passage descent$passage;

  public SurfaceOpenings.Passage descent$passage() {
    return descent$passage;
  }

  public void descent$passage(SurfaceOpenings.Passage value) {
    descent$passage = value;
  }

  @Unique private Support descent$support;

  public Support descent$written() {
    return descent$support;
  }

  public void descent$written(Support value) {
    descent$support = value;
  }

  // Our generator writes directly to sections. Relinquish ownership on normal
  // chunk writes by carvers, structures, neighboring features and other mods.
  @Inject(method = "setBlockState", at = @At("HEAD"))
  private void descent$release(
      BlockPos pos, BlockState state, boolean moved, CallbackInfoReturnable<BlockState> call) {
    if (descent$support != null) descent$support.release(pos);
  }
}
