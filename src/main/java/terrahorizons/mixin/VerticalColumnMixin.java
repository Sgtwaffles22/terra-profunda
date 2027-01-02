package terrahorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import terrahorizons.ColumnReuse;
import terrahorizons.OceanColumns;
import java.util.function.LongPredicate;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ColumnRenderView.class, remap = false)
abstract class VerticalColumnMixin {
  @WrapMethod(method = "mergeMultiData", remap = false)
  private static void terraHorizons$reduce(
      ColumnRenderView in, RenderDataPointReducingList list, LongPredicate model,
      ColumnRenderView out, Operation<Void> original) {
    var worker = OceanColumns.active() ? ColumnReuse.worker() : null;
    if (worker == null || !worker.accepts(in, out)) {
      original.call(in, list, model, out);
      return;
    }
    if (worker.reuse(in, out, model)) return;
    try {
      original.call(in, list, worker, out);
      worker.finish(in, out);
    } finally {
      worker.clear();
    }
  }
}
