package testfield;

import com.seibel.distanthorizons.core.level.IDhClientLevel;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.render.QuadTree.LodQuadTree;
import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import descenthorizons.RefreshBatch;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;

/** Exercise the actual mixin on DH's tree. No display, GPU uploads or external world needed. */
final class RefreshCheck {
  static void run(IDhServerLevel dh, boolean deep) {
    try {
      var client =
          (IDhClientLevel)
              Proxy.newProxyInstance(
                  IDhClientLevel.class.getClassLoader(),
                  new Class<?>[] {IDhClientLevel.class, IDhServerLevel.class},
                  (proxy, method, args) ->
                      switch (method.getName()) {
                        case "getServerLevelWrapper" -> dh.getServerLevelWrapper();
                        case "getLevelWrapper" -> dh.getLevelWrapper();
                        case "getGenericRendererRegister",
                            "getBeaconBeamRepo",
                            "getClientLevelWrapper" ->
                            null;
                        default -> throw new AssertionError(method.getName());
                      });
      RetrievalCheck.run(dh, client, deep);
      try (var tree = new LodQuadTree(client, 8192, 0, 0, null)) {
        var field =
            Arrays.stream(LodQuadTree.class.getDeclaredFields())
                .filter(f -> f.getType() == RefreshBatch.class)
                .findFirst()
                .orElseThrow();
        field.setAccessible(true);
        var pending = (RefreshBatch) field.get(tree);
        if ((pending != null) != deep) throw new AssertionError("wrong world scope");
        var original = LodQuadTree.class.getDeclaredField("sectionsToReload");
        original.setAccessible(true);
        var notifications = (Queue<?>) original.get(tree);
        for (int i = 0; i < 100; ++i) tree.queuePosToReload(DhSectionPos.encode((byte) 6, -4, 7));
        if (deep) {
          checkMeshes(tree, client, pending);
          if (!notifications.isEmpty()) throw new AssertionError("bypassed batching");
          var emitted = new java.util.ArrayDeque<Long>();
          pending.drain(emitted, 500, 25, System.nanoTime() + 600_000_000L);
          var expected = new HashSet<Long>();
          for (int x = -5; x <= -3; x++)
            for (int z = 6; z <= 8; z++) expected.add(DhSectionPos.encode((byte) 6, x, z));
          if (emitted.size() != 9 || !expected.equals(new HashSet<>(emitted)))
            throw new AssertionError("missing edge or diagonal");
          // An overlapping edit before a pending GPU retry should hand off only the three
          // newly affected neighbours, then admit all nine again after DH consumes them.
          long adjacent = DhSectionPos.encode((byte) 6, -3, 7);
          tree.queuePosToReload(adjacent);
          pending.drain(emitted, 500, 25, System.nanoTime() + 600_000_000L);
          for (int z = 6; z <= 8; z++) expected.add(DhSectionPos.encode((byte) 6, -2, z));
          if (emitted.size() != 12 || !expected.equals(new HashSet<>(emitted)))
            throw new AssertionError("bad overlap with native retries");
          emitted.clear();
          tree.queuePosToReload(adjacent);
          pending.drain(emitted, 500, 25, System.nanoTime() + 600_000_000L);
          if (emitted.size() != 9 || !emitted.contains(adjacent))
            throw new AssertionError("lost later edit");
        } else if (notifications.size() != 900) throw new AssertionError("default world modified");
        System.out.println("RESULT render notifications 900 -> " + (deep ? 9 : 900));
      }
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  private static LodRenderSection tile(LodQuadTree tree, IDhClientLevel client, int x, int coverage)
      throws ReflectiveOperationException {
    // Simulate an uploaded section without touching graphics hardware.
    var section =
        new LodRenderSection(DhSectionPos.encode((byte) 6, x, 0), tree, client, null) {
          @Override
          public boolean canRender() {
            return true;
          }
        };
    var counts = LodRenderSection.class.getDeclaredField("terrainColumnCounts");
    counts.setAccessible(true);
    counts.set(section, new int[] {0, 0, 0, 0, coverage});
    tree.setValue(section.pos, section);
    return section;
  }

  private static int redraws(LodQuadTree tree, long pos, int waiting, double progress) {
    var changes = new RefreshBatch();
    var dirty = new ArrayDeque<Long>();
    int count = 0;
    int last = -1;
    for (int ms = 0; ms <= 1700; ms += 25) {
      long now = ms * 1_000_000L;
      if (ms <= 1200 && ms % 300 == 0) changes.offer(pos, now);
      changes.drain(dirty, waiting, 25, now, tree, progress);
      if (!dirty.isEmpty()) {
        if (dirty.size() != 1 || dirty.remove() != pos)
          throw new AssertionError("lost or extra redraw");
        last = ms;
        count++;
      }
    }
    if (last < 1200 || changes.hasPending()) throw new AssertionError("last edit");
    return count;
  }

  private static void checkMeshes(LodQuadTree tree, IDhClientLevel client, RefreshBatch batch)
      throws ReflectiveOperationException {
    var a = tile(tree, client, 0, 1024);
    var b = tile(tree, client, 1, 1024);
    var partial = tile(tree, client, 2, 1023);
    var empty = tile(tree, client, 3, 0);
    var far = tile(tree, client, 4, 375);
    var normal = List.of(a, b, partial, empty, far);
    var loads = new ArrayList<>(normal);
    batch.prioritize(loads, 0, 1);
    if (!loads.equals(normal)) throw new AssertionError("normal order changed");
    batch.prioritize(loads, 0, 0);
    if (!loads.equals(List.of(partial, empty, a, b, far)))
      throw new AssertionError("holes behind redraws");
    loads = new ArrayList<>(normal);
    batch.prioritize(loads, 50, 0);
    if (!loads.equals(normal)) throw new AssertionError("deferred redraw starvation");
    loads.remove(a);
    batch.prioritize(loads, 50, 1);
    if (!loads.equals(List.of(partial, empty, b, far)))
      throw new AssertionError("missing busy priority");
    int regular = redraws(tree, a.pos, 0, 1);
    int initial = redraws(tree, a.pos, 0, 0);
    int busy = redraws(tree, a.pos, 500, 1);
    if (regular != 5 || initial != 3 || busy != 3 || redraws(tree, partial.pos, 500, 0) != 5)
      throw new AssertionError("unexpected redraw count " + regular + "/" + initial + "/" + busy);
    System.out.println(
        "RESULT mesh coverage priority, starvation and last edit passed. Handoffs "
            + regular
            + " -> "
            + initial
            + " startup / "
            + busy
            + " busy");
  }
}
