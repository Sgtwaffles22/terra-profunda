package descenthorizons;

import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.file.fullDatafile.GeneratedFullDataSourceProvider;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataUpdatePropagatorV2;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import descent.HorizonProgress;
import java.util.function.BooleanSupplier;

/** Only for synchronous tree admission checks. DH still owns the queue and all its futures. */
public final class PreviewPermit {
  private static final ThreadLocal<PreviewPermit> ACTIVE = new ThreadLocal<>();
  private final RetrievalBudget budget;
  private int pending;

  public PreviewPermit(RetrievalBudget budget) {
    this.budget = budget;
  }

  public boolean check(int pending, BooleanSupplier original) {
    var prev = ACTIVE.get();
    this.pending = pending;
    ACTIVE.set(this);
    try {
      return original.getAsBoolean();
    } finally {
      if (prev == null) ACTIVE.remove();
      else ACTIVE.set(prev);
    }
  }

  // Only the nearby-update threshold can be relaxed. In particular do not interfere
  // with migration, the native retrieval limit, world borders or server health.
  public static int nearby(int queued) {
    var current = ACTIVE.get();
    if (current == null) return queued;
    int limit = GeneratedFullDataSourceProvider.getMaxRetrievalQueueCount();
    if (queued < limit) return queued;
    HorizonProgress.waiting("nearby updates");
    var budget = current.budget;
    if (budget.previewOnly())
      return HorizonProgress.canPreview(current.pending) && queued < Math.min(900, 8 * limit) ? limit - 1 : queued;
    if (!HorizonProgress.canPreview(current.pending) || queued >= Math.min(900, 8 * limit) || current.pending >= 2)
      return queued;
    var loader = ThreadPoolUtil.getRenderLoadingExecutor();
    var file = ThreadPoolUtil.getFileHandlerExecutor();
    var gen = ThreadPoolUtil.getWorldGenExecutor();
    var updates = ThreadPoolUtil.getUpdatePropagatorExecutor();
    int capacity = FullDataUpdatePropagatorV2.getMaxPropagateTaskCount() / 2;
    if (loader == null
        || file == null
        || gen == null
        || updates == null
        || loader.isShutdown()
        || file.isShutdown()
        || gen.isShutdown()
        || updates.isShutdown()
        || loader.getQueueSize() >= capacity
        || file.getQueueSize() >= capacity
        || updates.getQueueSize() >= capacity
        || gen.getQueueSize() != 0
        || gen.getRunningTaskCount() != 0
        || !ThreadPoolUtil.worldGenThreadsCanRun()) return queued;
    return budget.reserve(System.nanoTime(), current.pending) ? limit - 1 : queued;
  }

  public static void sample(Object world, FullDataSourceV2 source, boolean completion) {
    // DH 3.5 fills new rough tiles through setApiDataPointColumn. The tile-level empty
    // flag can remain set until the later cache merge, even with 4096 populated columns.
    if (source == null || world == null || (!completion && source.isEmpty)) return;
    long pos = source.getPos();
    int width = DhSectionPos.getChunkWidth(pos);
    HorizonProgress.tile(
        world,
        completion,
        DhSectionPos.getMinCornerBlockX(pos) >> 4,
        DhSectionPos.getMinCornerBlockZ(pos) >> 4,
        width,
        (x, z) -> {
          var column = source.tryGetColumnAtRelPos(x, z);
          if (column == null) return false;
          // DH also supplies air-only columns. Air must not unlock the detailed pass.
          for (int i = 0; i < column.size(); ++i) {
            int id = FullDataPointUtil.getId(column.getLong(i));
            var state = source.mapping.getBlockStateWrapper(id);
            if (state != null && !state.isAir()) return true;
          }
          return false;
        });
  }
}
