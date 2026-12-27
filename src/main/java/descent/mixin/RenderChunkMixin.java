package descent.mixin;

import descent.RenderSnapshots;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.dimension.DimensionType;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets = "net.minecraft.client.renderer.chunk.RenderChunk")
abstract class RenderChunkMixin {
  @Unique
  private static final ResourceKey<DimensionType> descent$deep =
      ResourceKey.create(Registries.DIMENSION_TYPE, ResourceLocation.parse("descent:deep"));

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
    if (level.dimension() == Level.OVERWORLD && level.dimensionTypeRegistration().is(descent$deep))
      return RenderSnapshots.copy(states);
    return states.copy();
  }
}
