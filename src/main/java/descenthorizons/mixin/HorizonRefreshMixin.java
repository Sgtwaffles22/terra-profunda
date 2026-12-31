package descenthorizons.mixin;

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
import descent.Depth;
import descent.HorizonProgress;
import descenthorizons.EdgeRecovery;
import descenthorizons.HorizonOrder;
import descenthorizons.PreviewBounds;
import descenthorizons.PreviewPermit;
import descenthorizons.RefreshBatch;
import descenthorizons.RetrievalBudget;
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
  @Unique private RetrievalBudget descentHorizons$budget;
  @Unique private HorizonOrder descentHorizons$order;
  @Unique private EdgeRecovery descentHorizons$edge;
  @Unique private PreviewPermit descentHorizons$preview;
  @Unique private RefreshBatch descentHorizons$refresh;

  @Inject(method = "<init>", at = @At("RETURN"))
  private void descentHorizons$local(CallbackInfo ci) {
    if (level instanceof IDhServerLevel local
        && local.getServerLevelWrapper() != null
        && local.getServerLevelWrapper().getWrappedMcObject() instanceof Level world
        && Level.OVERWORLD.equals(world.dimension())
        && Depth.matches(world)) {
      descentHorizons$refresh = new RefreshBatch();
      descentHorizons$budget = new RetrievalBudget();
      descentHorizons$order = new HorizonOrder();
      descentHorizons$edge = new EdgeRecovery();
      descentHorizons$preview = new PreviewPermit(descentHorizons$budget);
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
  private boolean descentHorizons$dirty(
      ConcurrentLinkedQueue<Long> queue, Object key, Operation<Boolean> original) {
    return (descentHorizons$refresh != null
            && descentHorizons$refresh.offer((Long) key, System.nanoTime()))
        || original.call(queue, key);
  }

  @Inject(method = "reloadQueuedSections", at = @At("HEAD"))
  private void descentHorizons$release(CallbackInfo ci) {
    if (descentHorizons$refresh == null || !descentHorizons$refresh.hasPending()) return;
    // Use the same backlog as DH's world-gen admission check. Never change its limits.
    int threshold = FullDataUpdatePropagatorV2.getMaxPropagateTaskCount() / 2;
    int waiting = waitingRenderLoadCount;
    if (waiting < threshold / 2) {
      var loader = ThreadPoolUtil.getRenderLoadingExecutor();
      if (loader != null) waiting += loader.getQueueSize();
    }
    descentHorizons$refresh.drain(
        sectionsToReload,
        waiting,
        threshold,
        System.nanoTime(),
        (LodQuadTree) (Object) this,
        descentHorizons$active() ? HorizonProgress.progress() : 1);
  }

  @Unique
  private boolean descentHorizons$active() {
    return descentHorizons$budget != null
        && level instanceof IDhServerLevel local
        && local.getServerLevelWrapper() != null
        && HorizonProgress.owns(local.getServerLevelWrapper().getWrappedMcObject());
  }

  @WrapOperation(
      method = "loadQueuedSections",
      at = @At(value = "INVOKE", target = "Ljava/util/ArrayList;sort(Ljava/util/Comparator;)V"))
  private void descentHorizons$meshes(
      ArrayList<LodRenderSection> sections,
      Comparator<LodRenderSection> order,
      Operation<Void> original) {
    original.call(sections, order);
    if (descentHorizons$active())
      descentHorizons$refresh.prioritize(
          sections, waitingRenderLoadCount, HorizonProgress.progress());
  }

  // A backlog of unscheduled redraws can stop the tree from even looking for missing terrain.
  // Keep the provider, migration, movement, server health and active executor limits in charge.
  @ModifyReturnValue(method = "threadPoolCanAcceptWorldGenTasks", at = @At("RETURN"))
  private boolean descentHorizons$admit(boolean normal) {
    var budget = descentHorizons$budget;
    if (budget == null) return normal;
    if (queueThreadRunningRef.get()) return false;
    if (normal) {
      budget.normal();
      return true;
    }
    if (descentHorizons$active()) HorizonProgress.waiting("render or file queue");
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
        descentHorizons$active() && HorizonProgress.ready() && HorizonProgress.stationary());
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
  private boolean descentHorizons$room(
      FullDataSourceProviderV2 provider, Operation<Boolean> original) {
    var budget = descentHorizons$budget;
    if (budget == null) return original.call(provider);
    if (!budget.hasRoom()) return false;
    if (!descentHorizons$active()) return original.call(provider);
    if (HorizonProgress.defer(queuedGenerationPosSet.size())) {
      HorizonProgress.waiting("loading destination");
      return false;
    }
    if (!HorizonProgress.canPreview(queuedGenerationPosSet.size()) || !provider.getGeneratorPlan().surfaceGenEnabled) {
      boolean allowed = original.call(provider);
      if (!allowed) HorizonProgress.waiting("provider busy");
      return allowed;
    }
    return descentHorizons$preview.check(
        queuedGenerationPosSet.size(), () -> original.call(provider));
  }

  @WrapOperation(
      method = "startQueuedRetrievalTasks",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/file/fullDatafile/V2/FullDataSourceProviderV2;isRetrievalAllowed(J)Z"))
  private boolean descentHorizons$eligible(
      FullDataSourceProviderV2 provider, long pos, Operation<Boolean> original) {
    if (descentHorizons$budget != null && descentHorizons$budget.previewOnly()) {
      int detail = DhSectionPos.getDetailLevel(pos);
      if (detail < 7
          || (detail > 9 && (detail != 10 || !queuedGenerationPosSet.isEmpty()
              || !descentHorizons$edge.permits(pos, HorizonProgress.edgeRadius())))
          || !descentHorizons$active()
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
  private void descentHorizons$submit(CallbackInfo ci) {
    if (descentHorizons$budget != null) {
      descentHorizons$budget.submitted();
      descentHorizons$order.submitted();
    }
  }

  // Use DH's own camera/zoom target. Leave the original sort as the tie-breaker.
  @WrapOperation(
      method = "startQueuedRetrievalTasks",
      at = @At(value = "INVOKE", target = "Ljava/util/ArrayList;sort(Ljava/util/Comparator;)V"))
  private void descentHorizons$gaps(
      ArrayList<Long> missing,
      Comparator<Long> order,
      Operation<Void> original,
      @Local(index = 2) DhBlockPos2D focus,
      @Local(argsOnly = true) DhBlockPos2D camera) {
    // DH recopies the pending set on each pass. A camera move or radius
    // increase immediately makes a previously deferred tile eligible again.
    if (descentHorizons$active() && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled)
      PreviewBounds.trim(missing, camera, focus, HorizonProgress.previewRadius());
    // Track only DH's own unresolved surface tiles. Keep the existing ordering,
    // provider checks, retry cadence and single spare-preview budget intact.
    if (descentHorizons$edge != null) {
      int radius = HorizonProgress.edgeRadius();
      if (focus != null && radius >= 128 && descentHorizons$active()
          && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled)
        descentHorizons$edge.observe(missing, focus, radius, System.nanoTime());
      else descentHorizons$edge.reset();
    }
    if (descentHorizons$refresh != null && focus != null) {
      var view = HorizonProgress.view();
      if (view != null && descentHorizons$active()) {
        if (HorizonProgress.spreading() && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled) {
          descentHorizons$order.spread(missing, focus, order, new HorizonOrder.Priority(
              focus, view.progress(), view.forwardX(), view.forwardZ(), view.vanillaRadius()));
          return;
        }
        if (view.previewFirst() && fullDataSourceProvider.getGeneratorPlan().surfaceGenEnabled) {
          var priority = new HorizonOrder.Priority(
              focus, view.progress(), view.forwardX(), view.forwardZ(), view.vanillaRadius());
          descentHorizons$order.previews(missing, focus, order, priority);
          return;
        }
        descentHorizons$order.arrange(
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
