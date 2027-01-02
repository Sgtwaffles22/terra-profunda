package terrahorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import com.seibel.distanthorizons.core.render.RenderBufferHandler;
import com.seibel.distanthorizons.core.render.RenderParam;
import terra.HorizonProgress;
import terra.OceanView;
import terrahorizons.PreviewEdges;
import terrahorizons.RefreshBatch;
import java.util.ArrayList;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Filter only the draw list. Partial uploads still participate in retrieval and refinement. */
@Mixin(value = RenderBufferHandler.class, remap = false)
abstract class PreviewEdgeMixin {
  @Shadow @Final private ArrayList<LodRenderSection> tempProcessNodeList;
  @Unique private final PreviewEdges terraHorizons$edges = new PreviewEdges();
  @Unique private boolean terraHorizons$guard;

  @Inject(
      method = "buildRenderList",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/render/QuadTree/LodQuadTree;populateListWithEnabledRenderSections(Ljava/util/ArrayList;)V",
              shift = At.Shift.AFTER))
  private void terraHorizons$coverage(RenderParam param, CallbackInfo ci) {
    var view = HorizonProgress.view();
    terraHorizons$guard =
        view != null
            && view.previewFirst()
            && param.clientLevelWrapper != null
            && OceanView.limited(param.clientLevelWrapper.getWrappedMcObject());
    if (!terraHorizons$guard) return;
    var cam = param.exactCameraPosition;
    var grid = terraHorizons$edges;
    grid.begin((int) Math.floor(cam.x), (int) Math.floor(cam.z), view.vanillaRadius());
    for (int i = 0; i < tempProcessNodeList.size(); i++) {
      var section = tempProcessNodeList.get(i);
      if (!(section instanceof RefreshBatch.Coverage coverage)
          || !coverage.terraHorizons$covered()) continue;
      long pos = section.pos;
      grid.add(
          DhSectionPos.getMinCornerBlockX(pos),
          DhSectionPos.getMinCornerBlockZ(pos),
          DhSectionPos.getBlockWidth(pos));
    }
    grid.connect();
  }

  @WrapOperation(
      method = "buildRenderList",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/render/QuadTree/LodRenderSection;getRenderingEnabled()Z"))
  private boolean terraHorizons$drawPreview(
      LodRenderSection section, Operation<Boolean> original) {
    if (!original.call(section)) return false;
    if (!terraHorizons$guard) return true;
    long pos = section.pos;
    return terraHorizons$edges.visible(
        DhSectionPos.getMinCornerBlockX(pos),
        DhSectionPos.getMinCornerBlockZ(pos),
        DhSectionPos.getBlockWidth(pos));
  }
}
