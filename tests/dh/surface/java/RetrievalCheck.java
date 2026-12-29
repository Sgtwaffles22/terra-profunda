package testfield;

import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.core.file.fullDatafile.GeneratedFullDataSourceProvider;
import com.seibel.distanthorizons.core.file.fullDatafile.V2.FullDataSourceProviderV2;
import com.seibel.distanthorizons.core.generation.tasks.DataSourceRetrievalResult;
import com.seibel.distanthorizons.core.level.IDhClientLevel;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import com.seibel.distanthorizons.core.render.QuadTree.LodQuadTree;
import descent.HorizonProgress;
import descenthorizons.PreviewPermit;
import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

final class RetrievalCheck {
  // Keep the native tree and scheduling loop. Only the requests themselves are synthetic.
  private static final class Provider extends FullDataSourceProviderV2 {
    int count;
    int backlog;
    long last;

    @Override
    public EDhApiGeneratorPlan getGeneratorPlan() {
      return EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS;
    }

    boolean enabled = true;
    final long excluded = DhSectionPos.encode((byte) 6, 1, 0);

    Provider(IDhServerLevel dh) throws Exception {
      super(
          dh,
          dh.getSaveStructure(),
          Files.createTempDirectory(java.nio.file.Path.of("."), "queue-check").toFile());
    }

    public boolean canQueueRetrievalNow() {
      return enabled
          && (backlog == 0
              || PreviewPermit.nearby(backlog)
                  < GeneratedFullDataSourceProvider.getMaxRetrievalQueueCount());
    }

    public boolean isRetrievalAllowed(long pos) {
      return pos != excluded;
    }

    public CompletableFuture<DataSourceRetrievalResult> queuePositionForRetrieval(Long pos) {
      if (!enabled || pos == excluded) throw new AssertionError("ignored provider");
      last = pos;
      count++;
      return new CompletableFuture<>();
    }
  }

  @SuppressWarnings("unchecked")
  static void early(IDhServerLevel dh, IDhClientLevel client) {
    try (var provider = new Provider(dh);
        var tree = new LodQuadTree(client, 8192, 0, 0, provider)) {
      Object level = dh.getServerLevelWrapper().getWrappedMcObject();
      var gate = LodQuadTree.class.getDeclaredMethod("threadPoolCanAcceptWorldGenTasks");
      var start =
          LodQuadTree.class.getDeclaredMethod("startQueuedRetrievalTasks", DhBlockPos2D.class);
      var todo = LodQuadTree.class.getDeclaredField("missingGenerationPosSet");
      gate.setAccessible(true);
      start.setAccessible(true);
      todo.setAccessible(true);
      var missing = (Set<Long>) todo.get(tree);
      long fine = DhSectionPos.encode((byte) 6, 0, 0),
          preview = DhSectionPos.encode((byte) 7, 0, 2);
      missing.add(fine);
      missing.add(preview);
      missing.add(DhSectionPos.encode((byte) 7, 0, 3));
      provider.backlog = GeneratedFullDataSourceProvider.getMaxRetrievalQueueCount() + 1;
      if (provider.canQueueRetrievalNow()) throw new AssertionError("unscoped permit");
      for (int mode = 0; mode < 3; mode++) {
        HorizonProgress.tick(level, 0, 0, 0, 0, 0, 12, 256, mode == 0, false);
        if (mode == 1) provider.backlog = 1000;
        if (mode == 2)
          provider.backlog = GeneratedFullDataSourceProvider.getMaxRetrievalQueueCount() + 1;
        if (!(boolean) gate.invoke(tree)) throw new AssertionError("busy fixture");
        start.invoke(tree, DhBlockPos2D.ZERO);
        if (mode < 2 && provider.count != 0)
          throw new AssertionError("unhealthy or excessive backlog bypass");
      }
      if (provider.count != 1
          || provider.last != preview
          || missing.size() != 2
          || !missing.contains(fine))
        throw new AssertionError(
            "expected one preview, got " + provider.count + " " + HorizonProgress.stats());
      if (provider.canQueueRetrievalNow()) throw new AssertionError("leaked permit");
      provider.backlog = 0;
      if (!(boolean) gate.invoke(tree)) throw new AssertionError("resume fixture");
      start.invoke(tree, DhBlockPos2D.ZERO);
      if (provider.count != 3 || !missing.isEmpty()) throw new AssertionError("starved refinement");
      System.out.println(
          "RESULT nearby saturation: pressure 0, overload 0, idle 1 surface, recovery 3 total");
    } catch (Exception e) {
      throw new AssertionError(e);
    } finally {
      HorizonProgress.reset();
    }
  }

  @SuppressWarnings("unchecked")
  static void run(IDhServerLevel dh, IDhClientLevel client, boolean deep) {
    if (deep) early(dh, client);
    try (var provider = new Provider(dh);
        var tree = new LodQuadTree(client, 8192, 0, 0, provider)) {
      var gate = LodQuadTree.class.getDeclaredMethod("threadPoolCanAcceptWorldGenTasks");
      var start =
          LodQuadTree.class.getDeclaredMethod("startQueuedRetrievalTasks", DhBlockPos2D.class);
      var load = LodQuadTree.class.getDeclaredField("waitingRenderLoadCount");
      var todo = LodQuadTree.class.getDeclaredField("missingGenerationPosSet");
      var busy = LodQuadTree.class.getDeclaredField("queueThreadRunningRef");
      for (var f : new java.lang.reflect.AccessibleObject[] {gate, start, load, todo, busy}) {
        f.setAccessible(true);
      }
      var missing = (Set<Long>) todo.get(tree);
      for (int x = 1; x <= 10; x++) missing.add(DhSectionPos.encode((byte) 6, x, 0));
      load.setInt(tree, 500);
      var running = (AtomicBoolean) busy.get(tree);
      running.set(true);
      if ((boolean) gate.invoke(tree)) throw new AssertionError("concurrent pass");
      running.set(false);
      boolean admitted = (boolean) gate.invoke(tree);
      if (admitted != deep) throw new AssertionError("wrong admission decision " + admitted);
      if (admitted) {
        provider.enabled = false;
        start.invoke(tree, DhBlockPos2D.ZERO);
        if (provider.count != 0) throw new AssertionError("provider override");
        provider.enabled = true;
        start.invoke(tree, DhBlockPos2D.ZERO);
        start.invoke(tree, DhBlockPos2D.ZERO);
        if (provider.count != 2 || missing.size() != 8 || !missing.contains(provider.excluded))
          throw new AssertionError("lost work or exceeded budget " + provider.count);
        if ((boolean) gate.invoke(tree)) throw new AssertionError("too many pending");
      }
      int paced = provider.count;
      load.setInt(tree, 0);
      if (!(boolean) gate.invoke(tree)) throw new AssertionError("normal admission");
      start.invoke(tree, DhBlockPos2D.ZERO);
      if (provider.count != 9 || !missing.equals(Set.of(provider.excluded)))
        throw new AssertionError("normal scheduling stayed capped");
      System.out.println(
          "RESULT retrieval backlog=" + paced + " total=" + provider.count + " excluded=1");
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }
}
