package terra.mixin;

import terra.Support;
import terra.SurfaceOpenings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProtoChunk.class)
abstract class GeneratedBlocksMixin implements Support.Owner, SurfaceOpenings.Owner {
  @Unique private SurfaceOpenings.Passage terra$passage;

  public SurfaceOpenings.Passage terra$passage() {
    return terra$passage;
  }

  public void terra$passage(SurfaceOpenings.Passage value) {
    terra$passage = value;
  }

  @Unique private Support terra$support;

  public Support terra$written() {
    return terra$support;
  }

  public void terra$written(Support value) {
    terra$support = value;
  }

  // Our generator writes directly to sections. Relinquish ownership on normal
  // chunk writes by carvers, structures, neighboring features and other mods.
  @Inject(method = "setBlockState", at = @At("HEAD"))
  private void terra$release(
      BlockPos pos, BlockState state, boolean moved, CallbackInfoReturnable<BlockState> call) {
    if (terra$support != null) terra$support.release(pos);
  }
}
