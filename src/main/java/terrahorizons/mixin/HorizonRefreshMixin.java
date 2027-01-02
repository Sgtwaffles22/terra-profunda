package terrahorizons.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataSourceProviderV2;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataUpdatePropagatorV2;
import com.seibel.distanthorizons.core.level.IDhClientLevel;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import com.seibel.distanthorizons.core.render.QuadTree.LodQuadTree;
import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import terra.Depth;
import terra.HorizonProgress;
import terrahorizons.EdgeRecovery;
import terrahorizons.HorizonOrder;
import terrahorizons.PreviewBounds;
import terrahorizons.PreviewPermit;
import terrahorizons.RefreshBatch;
import terrahorizons.RetrievalBudget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** DH 3.5.0 local deep worlds only. Keep the native renderer, queue limits and retrieval checks. */
@Mixin(value = LodQuadTree.class, remap = false)
abstract class HorizonRefreshMixin {
  @Shadow @Final private IDhClientLevel level;
  @Shadow @Final private FullDataSourceProviderV2 fullDataSourceProvider;
  @Shadow @Final private ConcurrentLinkedQueue<Long> sectionsToReload;
  @Shadow private int waitingRenderLoadCount;
  @Shadow @Final private AtomicBoolean queueThreadRunningRef;
  @Shadow @Final private Set<Long> queuedGenerationPosSet;
  @Unique private RetrievalBudget terraHorizons$budget;
  @Unique private HorizonOrder terraHorizons$order;
  @Unique private EdgeRecovery terraHorizons$edge;
  @Unique private PreviewPermit terraHorizons$preview;
  @Unique private RefreshBatch terraHorizons$refresh;

  @Inject(method = "<init>", at = @At("RETURN"))
  private void terraHorizons$local(CallbackInfo ci) {
    if (level instanceof IDhServerLevel local
        && local.getServerLevelWrapper() != null
        && local.getServerLevelWrapper().getWrappedMcObject() instanceof Level world
        && Level.OVERWORLD.equals(world.dimension())
        && Depth.matches(world)) {
      terraHorizons$refresh = new RefreshBatch();
      terraHorizons$budget = new RetrievalBudget();
      terraHorizons$order = new HorizonOrder();
      terraHorizons$edge = new EdgeRecovery();
      terraHorizons$preview = new PreviewPermit(terraHorizons$budget);
    }
  }

  // Let DH resolve every neighbour, including diagonals. Only merge identical dirty notices.
  @WrapOperation(
      method = "queuePosToReload",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/concurrent/ConcurrentLinkedQueue;add(Ljava/lang/Object;)Z"),
      require = 6)
  private boolean terraHorizons$dirty(
      ConcurrentLinkedQueue<Long> queue, Object key, Operation<Boolean> original) {
    return (terraHorizons$refresh != null
            && terraHorizons$refresh.offer((Long) key, System.nanoTime()))
        || original.call(queue, key);
  }

  @Inject(method = "reloadQueuedSections", at = @At("HEAD"))
  private void terraHorizons$release(CallbackInfo ci) {
    if (terraHorizons$refresh == null || !terraHorizons$refresh.hasPending()) return;
    // Use the same backlog as DH's world-gen admission check. Never change its limits.
    int threshold = FullDataUpdatePropagatorV2.getMaxPropagateTaskCount() / 2;
    int waiting = waitingRenderLoadCount;
    if (waiting < threshold / 2) {
      var loader = ThreadPoolUtil.getRenderLoadingExecutor();
      if (loader != null) waiting += loader.getQueueSize();
    }
    terraHorizons$refresh.drain(
        sectionsToReload,
        waiting,
        threshold,
        System.nanoTime(),
        (LodQuadTree) (Object) this,
        terraHorizons$active() ? HorizonProgress.progress() : 1);
  }

  @Unique
  private boolean terraHorizons$active() {
    return terraHorizons$budget != null
        && level instanceof IDhServerLevel local
        && local.getServerLevelWrapper() != null
        && HorizonProgress.owns(local.getServerLevelWrapper().getWrappedMcObject());
  }

  @WrapOperation(
      method = "loadQueuedSections",
      at = @At(value = "INVOKE", target = "Ljava/util/ArrayList;sort(Ljava/util/Comparator;)V"))
  private void terraHorizons$meshes(
      ArrayList<LodRenderSection> sections,
      Comparator<LodRenderSection> order,
      Operation<Void> original) {
    original.call(sections, order);
    if (terraHorizons$active())
      terraHorizons$refresh.prioritize(
          sections, waitingRenderLoadCount, HorizonProgress.progress());
  }

  // A backlog of unscheduled redraws can stop the tree from even looking for missing terrain.
  // Keep the provider, migration, movement, server health and active executor limits in charge.
  @ModifyReturnValue(method = "threadPoolCanAcceptWorldGenTasks", at = @At("RETURN"))
  private boolean terraHorizons$admit(boolean normal) {
    var budget = terraHorizons$budget;
    if (budget == null) return normal;
    if (queueThreadRunningRef.get()) return false;
    if (normal) {
      budget.normal();
      return true;
    }
    if (terraHorizons$active()) HorizonProgress.waiting("render or file queue");
    if (waitingRenderLoadCount <= 0) return false;
    var gen = ThreadPoolUtil.getWorldGenExecutor();
    var loader = ThreadPoolUtil.getRenderLoadingExecutor();
    var file = ThreadPoolUtil.getFileHandlerExecutor();
    var updates = ThreadPoolUtil.getUpdatePropagatorExecutor();
    if (gen == null
        || loader == null
        || file == null
        || updates == null
        || gen.isShutdown()
        || loader.isShutdown()
        || file.isShutdown()
        || updates.isShutdown()
        || gen.getRunningTaskCount() != 0
        || gen.getQueueSize() != 0) return false;
    return budget.allow(
        System.nanoTime(),
        waitingRenderLoadCount,
        FullDataUpdatePropagatorV2.getMaxPropagateTaskCount() / 2,
        loader.getQueueSize(),
        file.getQueueSize(),
        updates.getQueueSize(),
        queuedGenerationPosSet.size(),
        terraHorizons$active() && HorizonProgress.ready() && HorizonProgress.stationary());
  }

  // The tree first checks on its tick thread and then on its private worker.
  // Both must see the same one-request cap, even on the worker's retry loop.
  @WrapOperation(
      method = {"updateAllRenderSections", "startQueuedRetrievalTasks"},
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/file/fullDatafile/V2/FullDataSourceProviderV2;canQueueRetrievalNow()Z"),
      require = 2)
  private boolean terraHorizons$room(
      FullDataSourceProviderV2 provider, Operation<Boolean> original) {
    var budget = terraHorizons$budget;
    if (budget == null) return original.call(provider);
    if (!budget.hasRoom()) return false;
    if (!terraHorizons$active()) return original.call(provider);
    if (HorizonProgress.defer(queuedGenerationPosSet.size())) {
      HorizonProgress.waiting("loading destination");
      return false;
    }
    if (!HorizonProgress.canPreview(queuedGenerationPosSet.size()) || !provider.getGeneratorPlan().surfaceGenEnabled) {
      boolean allowed = original.call(provider);
      if (!allowed) HorizonProgress.waiting("provider busy");
      return allowed;
    }
    return terraHorizons$preview.check(
        queuedGenerationPosSet.size(), () -> original.call(provider));
  }

  @WrapOperation(
      method = "startQueuedRetrievalTasks",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/file/fullDatafile/V2/FullDataSourceProviderV2;isRetrievalAllowed(J)Z"))
  private boolean terraHorizons$eligible(
      FullDataSourceProviderV2 provider, long pos, Operation<Boolean> original) {
    if (terraHorizons$budget != null && terraHorizons$budget.previewOnly()) {
      int detail = DhSectionPos.getDetailLevel(pos);
      if (detail < 7
          || (detail > 9 && (detail != 10 || !queuedGenerationPosSet.isEmpty()
              || !terraHorizons$edge.permits(pos, HorizonProgress.edgeRadius())))
          || !terraHorizons$active()
          || !HorizonProgress.canPreview(queuedGenerationPosSet.size())
          || !provider.getGeneratorPlan().surfaceGenEnabled) return false;
    }
    return original.call(provider, pos);
  }

  // DH records a queued position only after receiving a non-null, non-failed future.
  @Inject(
      method = "startQueuedRetrievalTasks",
      at =
          @At(
              value = "INVOKE",
              target = "Ljava/util/Set;add(Ljava/lang/Object;)Z",
              shift = At.Shift.AFTER))
  private void terraHorizons$submit(CallbackInfo ci) {
    if (terraHorizons$budget != null) {
      terraHorizons$budget.submitted();
      terraHorizons$order.submitted();
    }
  }

  // Use DH's own camera/zoom target. Leave the original sort as the tie-breaker.
  @WrapOperation(
      method = "startQueuedRetrievalTasks",
      at = @At(value = "INVOKE", target = "Ljava/util/ArrayList;sort(Ljava/util/Comparator;)V"))
  private void terraHorizons$gaps(
      ArrayList<Long> missing,
      Comparator<Long> order,
      Operation<Void> original,
      @Local(index = 2) DhBlockPos2D focus,
      @Local(argsOnly = true) DhBlockPos2D camera) {
    // DH recopies the pending set on each pass. A camera move or radius
    // increase immediately makes a previously deferred tile eligible again.
    if (terraHorizons$active() && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled)
      PreviewBounds.trim(missing, camera, focus, HorizonProgress.previewRadius());
    // Track only DH's own unresolved surface tiles. Keep the existing ordering,
    // provider checks, retry cadence and single spare-preview budget intact.
    if (terraHorizons$edge != null) {
      int radius = HorizonProgress.edgeRadius();
      if (focus != null && radius >= 128 && terraHorizons$active()
          && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled)
        terraHorizons$edge.observe(missing, focus, radius, System.nanoTime());
      else terraHorizons$edge.reset();
    }
    if (terraHorizons$refresh != null && focus != null) {
      var view = HorizonProgress.view();
      if (view != null && terraHorizons$active()) {
        if (HorizonProgress.spreading() && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled) {
          terraHorizons$order.spread(missing, focus, order, new HorizonOrder.Priority(
              focus, view.progress(), view.forwardX(), view.forwardZ(), view.vanillaRadius()));
          return;
        }
        if (view.previewFirst() && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled) {
          var priority = new HorizonOrder.Priority(
              focus, view.progress(), view.forwardX(), view.forwardZ(), view.vanillaRadius());
          terraHorizons$order.previews(missing, focus, order, priority);
          return;
        }
        terraHorizons$order.arrange(
            missing,
            focus,
            order,
            view.progress(),
            view.forwardX(),
            view.forwardZ(),
            view.vanillaRadius());
        return;
      }
      order = RefreshBatch.nearestGap(focus, order);
    }
    original.call(missing, order);
  }
}
