package terrahorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.seibel.distanthorizons.core.dataObjects.render.bufferBuilding.LodQuadBuilder;
import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import terrahorizons.OceanColumns;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LodRenderSection.class, remap = false)
abstract class OceanSectionMixin {
  @Shadow @Final private IClientLevelWrapper clientLevelWrapper;
  @Unique private volatile int terraHorizons$uploadMode;
  @Unique private volatile int terraHorizons$displayMode;

  // Snapshot the camera once for the mesh, including all neighbouring edge samples.
  @WrapMethod(method = "getAndBuildRenderData", remap = false)
  private LodQuadBuilder terraHorizons$oceanMesh(Operation<LodQuadBuilder> original) {
    try (var mesh = OceanColumns.begin(clientLevelWrapper)) {
      var builder = original.call();
      if (builder != null) terraHorizons$uploadMode = mesh == null ? 0 : mesh.mode();
      return builder;
    }
  }

  // A cancelled or failed upload must not mark the old buffer as up to date.
  @Inject(method = "lambda$uploadToGpuAsync$0",
      at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER,
          target = "Lcom/seibel/distanthorizons/core/render/QuadTree/LodRenderSection;renderBufferContainer:Lcom/seibel/distanthorizons/core/dataObjects/render/bufferBuilding/LodBufferContainer;"))
  private void terraHorizons$oceanUploaded(CallbackInfo ci) {
    terraHorizons$displayMode = terraHorizons$uploadMode;
  }

  @ModifyReturnValue(method = "gpuUploadComplete", at = @At("RETURN"))
  private boolean terraHorizons$rebuildOcean(boolean complete) {
    return complete && !OceanColumns.stale(terraHorizons$displayMode, clientLevelWrapper);
  }
}
