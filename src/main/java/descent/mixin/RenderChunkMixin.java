package descent.mixin;

import descent.RenderSnapshots;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.chunk.RenderChunk")
abstract class RenderChunkMixin {

  // A replacement renderer may have removed this call. Leave its own snapshots alone.
  @Redirect(
      method = "<init>",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/chunk/PalettedContainer;copy()Lnet/minecraft/world/level/chunk/PalettedContainer;"),
      require = 0)
  private PalettedContainer<BlockState> descent$copy(
      PalettedContainer<BlockState> states, LevelChunk chunk) {
    var level = chunk.getLevel();
    if (level.dimension() == Level.OVERWORLD && descent.Depth.matches(level))
      return RenderSnapshots.copy(states);
    return states.copy();
  }
}
