package testfield;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.core.api.internal.chunkUpdating.ChunkUpdateData;
import com.seibel.distanthorizons.core.api.internal.chunkUpdating.ChunkUpdateQueueManager;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import java.lang.management.ManagementFactory;
import java.util.function.BooleanSupplier;

/** Exercise the real DH queue worker with an isolated chunk copy on a throwaway server. */
final class UpdateQueueCheck {
  private static final class Worker extends ChunkUpdateQueueManager {
    volatile Thread owner;
    volatile long passes;

    Worker() {
      super("descent-queue-test");
    }

    @Override
    public void processQueue() {
      if (owner == null) owner = Thread.currentThread();
      passes++;
      super.processQueue();
    }
  }

  private static void await(BooleanSupplier ready, String reason) throws InterruptedException {
    long start = System.nanoTime();
    while (!ready.getAsBoolean()) {
      if (System.nanoTime() - start > 5_000_000_000L) throw new AssertionError(reason);
      Thread.sleep(1);
    }
  }

  static void run(IDhServerLevel dh, ChunkWrapper_neoforge loaded) {
    Worker q = new Worker();
    try {
      await(() -> q.owner != null && q.owner.getState() == Thread.State.WAITING, "worker startup");
      var cpu = ManagementFactory.getThreadMXBean();
      long id = q.owner.threadId();
      var copy = loaded.copy();
      var pos = copy.getChunkPos();
      var before = q.passes;
      var cpuStart =
          cpu.isThreadCpuTimeSupported() && cpu.isThreadCpuTimeEnabled()
              ? cpu.getThreadCpuTime(id)
              : -1L;
      var update = new ChunkUpdateData(copy, dh);
      q.addItemToUpdateQueue(pos, update);
      await(() -> q.passes != before, "lost enqueue wakeup");
      await(() -> q.updateQueue.isEmpty(), "debounced update stalled");
      long elapsed = System.nanoTime() - update.firstQueuedNanoTime;
      long used = cpuStart < 0 ? -1L : cpu.getThreadCpuTime(id) - cpuStart;
      long passes = q.passes - before;
      System.out.printf(
          "RESULT queue passes=%d elapsed_us=%d worker_cpu_us=%d%n",
          passes, elapsed / 1000, used < 0 ? -1L : used / 1000);
      if (elapsed < ChunkUpdateQueueManager.UPDATE_DEBOUNCE_NANOS) {
        throw new AssertionError("dispatch preceded the DH debounce deadline");
      }
      if (!Boolean.getBoolean("descent.queueBaseline") && passes > 500) {
        throw new AssertionError("worker spun while waiting");
      }
      // Closing with another item waiting must interrupt the private worker promptly.
      await(() -> !q.contains(pos), "worker failed to finish");
      await(() -> q.owner.getState() == Thread.State.WAITING, "worker did not go idle");
      long idle = q.passes;
      q.addItemToUpdateQueue(pos, new ChunkUpdateData(loaded.copy(), dh));
      await(() -> q.passes != idle, "worker failed to resume");
      if (!Boolean.getBoolean("descent.queueBaseline")) {
        await(() -> q.owner.getState() == Thread.State.TIMED_WAITING, "debounce wait");
      }
      q.addItemToPreUpdateQueue(pos, new ChunkUpdateData(loaded.copy(), dh));
      await(q.preUpdateQueue::isEmpty, "pre-update ignored");
      q.close();
      await(() -> !q.owner.isAlive(), "worker did not stop");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AssertionError(e);
    } finally {
      q.close();
    }
  }
}
