package testfield;

import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.core.generation.queues.WorldGenerationQueue;
import com.seibel.distanthorizons.core.generation.tasks.DataSourceRetrievalTask;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import descent.HorizonProgress;
import java.lang.reflect.Proxy;
import java.util.Map;

final class OrderQueueCheck {
  @SuppressWarnings("unchecked")
  static void run(IDhServerLevel dh) {
    // Force DH's own split completion for every picked task. No world writes.
    var generator =
        (IDhApiWorldGenerator)
            Proxy.newProxyInstance(
                IDhApiWorldGenerator.class.getClassLoader(),
                new Class<?>[] {IDhApiWorldGenerator.class},
                (proxy, method, args) ->
                    switch (method.getName()) {
                      case "getSmallestDataDetailLevel", "getLargestDataDetailLevel" -> (byte) 5;
                      case "close" -> null;
                      case "toString" -> "split-only";
                      default -> throw new AssertionError(method.getName());
                    });
    try (var queue = new WorldGenerationQueue(generator, dh)) {
      var tasks = WorldGenerationQueue.class.getDeclaredField("waitingTaskByPos");
      tasks.setAccessible(true);
      var pending = (Map<Long, DataSourceRetrievalTask>) tasks.get(queue);
      var choose =
          WorldGenerationQueue.class.getDeclaredMethod(
              "tryStartNextWorldGenTask", DhBlockPos2D.class);
      choose.setAccessible(true);
      var center = DhBlockPos2D.ZERO;
      var local = new DataSourceRetrievalTask(DhSectionPos.encode((byte) 6, 0, 0), (byte) 0);
      var surface = new DataSourceRetrievalTask(DhSectionPos.encode((byte) 7, 0, 2), (byte) 1);
      var other = new DataSourceRetrievalTask(DhSectionPos.encode((byte) 7, 0, 3), (byte) 1);
      var third = new DataSourceRetrievalTask(DhSectionPos.encode((byte) 8, 0, 2), (byte) 2);
      var fourth = new DataSourceRetrievalTask(DhSectionPos.encode((byte) 8, 0, 3), (byte) 2);
      for (var task : new DataSourceRetrievalTask[] {local, surface, other, third, fourth})
        pending.put(task.pos, task);
      Object world = dh.getServerLevelWrapper().getWrappedMcObject();
      HorizonProgress.tick(new Object(), 0, 0, 0f, 0, 0, 12, 256, false, false);
      choose.invoke(queue, center);
      if (!local.future.isDone() || surface.future.isDone())
        throw new AssertionError("picker affected unrelated world");
      local = new DataSourceRetrievalTask(local.pos, (byte) 0);
      pending.put(local.pos, local);
      HorizonProgress.tick(world, 0, 0, 0f, 0, 0, 12, 256, false, false);
      choose.invoke(queue, center);
      if (!surface.future.isDone() || local.future.isDone())
        throw new AssertionError("surface wait");
      choose.invoke(queue, center);
      choose.invoke(queue, center);
      if (!other.future.isDone() || !third.future.isDone() || local.future.isDone())
        throw new AssertionError("second and third preview turns");
      choose.invoke(queue, center);
      if (!local.future.isDone() || fourth.future.isDone())
        throw new AssertionError("ordinary turn");
      choose.invoke(queue, center);
      if (!fourth.future.isDone() || !pending.isEmpty()) throw new AssertionError("queue drain");
      System.out.println(
          "RESULT DH picker scope, three wider previews, nearest gap and final split passed");
    } catch (Exception e) {
      throw new AssertionError(e);
    } finally {
      HorizonProgress.reset();
    }
  }
}
