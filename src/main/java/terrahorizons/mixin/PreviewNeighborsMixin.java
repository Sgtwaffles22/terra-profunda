package terrahorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhRoughSurfaceGenerator_neoforge;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IServerLevelWrapper;
import terra.Depth;
import terrahorizons.PreviewNeighbors;
import terrahorizons.SurfaceSamples;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value = DhRoughSurfaceGenerator_neoforge.class, remap = false)
abstract class PreviewNeighborsMixin {
  @Shadow @Final private IServerLevelWrapper serverLevelWrapper;

  @WrapMethod(method = "generateSurface", remap = false)
  private void terraHorizons$climate(
      int x,
      int z,
      int w,
      int h,
      byte detail,
      IDhApiFullDataSource data,
      EDhApiDistantGeneratorMode mode,
      Consumer<IDhApiFullDataSource> done,
      Operation<Void> original) {
    if (detail >= 0
        && detail <= 2
        && serverLevelWrapper.getWrappedMcObject() instanceof ServerLevel level
        && Depth.matches(level)) {
      var src = level.getChunkSource();
      try (var samples = detail <= 1 ? new SurfaceSamples() : null;
          var grid =
              src.getGenerator()
                          instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator gen
                      && gen.getBiomeSource() instanceof terra.Strata strata
                      && strata.ascension
                  ? new terra.PreviewGrid(gen, src.randomState(), detail)
                  : null) {
        original.call(x, z, w, h, detail, data, mode, done);
      }
    } else original.call(x, z, w, h, detail, data, mode, done);
  }

  // Only replace private sort scratch. The original input, output and
  // neighborhood traversal stay with DH. HorizonsPlugin pins the version.
  @ModifyArg(
      method = "generateSurface",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/common/wrappers/worldGeneration/DhRoughSurfaceGenerator_neoforge;smoothUnderwaterSpikes(ILit/unimi/dsi/fastutil/longs/LongArrayList;Lit/unimi/dsi/fastutil/longs/LongArrayList;Lit/unimi/dsi/fastutil/longs/LongArrayList;II)V"),
      index = 3,
      require = 0)
  private LongArrayList terraHorizons$boundedSort(LongArrayList scratch) {
    return serverLevelWrapper.getWrappedMcObject() instanceof ServerLevel level
            && Depth.matches(level)
        ? new PreviewNeighbors()
        : scratch;
  }
}
