package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.api.internal.chunkUpdating.ChunkPosQueue;
import com.seibel.distanthorizons.core.api.internal.chunkUpdating.ChunkUpdateData;
import com.seibel.distanthorizons.core.api.internal.chunkUpdating.ChunkUpdateQueueManager;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import descenthorizons.LightReach;
import java.util.ArrayList;
import java.util.concurrent.TimeUnit;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Yield DH's private queue worker while the closest update cannot be dispatched. */
@Mixin(value = ChunkUpdateQueueManager.class, remap = false)
abstract class UpdateQueueMixin {
  @Shadow @Final private Object queueThreadNotifier;
  @Shadow @Final public ChunkPosQueue preUpdateQueue;
  @Shadow @Final public ChunkPosQueue updateQueue;
  @Shadow @Final public static long UPDATE_DEBOUNCE_NANOS;

  // Only the worker loop waits. Keep direct calls to processQueue() non-blocking.
  @Inject(
      method = "runQueueingLoop",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/api/internal/chunkUpdating/ChunkUpdateQueueManager;processQueue()V",
              shift = At.Shift.AFTER))
  private void descentHorizons$waitForDispatch(CallbackInfo ci) throws InterruptedException {
    if (!preUpdateQueue.isEmpty() || updateQueue.isEmpty()) return;
    synchronized (queueThreadNotifier) {
      // DH producers notify this monitor on enqueue. Recheck under the lock so an incoming
      // pre-update never has to wait for a different chunk's debounce deadline.
      if (!preUpdateQueue.isEmpty()) return;
      var head = updateQueue.peekClosest();
      if (head == null) return;
      long left = UPDATE_DEBOUNCE_NANOS - (System.nanoTime() - head.firstQueuedNanoTime);
      if (left > 0) {
        // Reconsider the player's position at least once per 5 ms of requested wait.
        TimeUnit.NANOSECONDS.timedWait(queueThreadNotifier, Math.min(left, 5_000_000L));
      } else {
        var workers = ThreadPoolUtil.getChunkToLodBuilderExecutor();
        // Match DH 3.5.0's own admission test. Worker completion has no enqueue signal.
        if (workers == null || workers.getQueueSize() > 8 * workers.getPoolSize()) {
          queueThreadNotifier.wait(1L);
        }
      }
    }
  }

  // DH checks both queues before entering this monitor, leaving a window for a lost
  // notification. Close it under the existing monitor without changing DH shutdown.
  @WrapWithCondition(
      method = "runQueueingLoop",
      at = @At(value = "INVOKE", target = "Ljava/lang/Object;wait()V"))
  private boolean descentHorizons$stillIdle(Object notifier) {
    return preUpdateQueue.isEmpty() && updateQueue.isEmpty();
  }

  @WrapOperation(
      method = "processChunkUpdate",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/generation/DhLightingEngine;bakeChunkBlockLighting(Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;Ljava/util/ArrayList;I)V"))
  private void descentHorizons$lightCenter(
      DhLightingEngine engine,
      IChunkWrapper center,
      ArrayList<IChunkWrapper> area,
      int sky,
      Operation<Void> original,
      @Local(argsOnly = true) ChunkUpdateData data) {
    LightReach.bake(data.dhLevel, center, area, () -> original.call(engine, center, area, sky));
  }
}
