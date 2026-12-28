package testmod;

import static testmod.Probe.require;

import descent.VerticalWindow;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public final class VerticalProbe {
  private static final LongOpenHashSet active = new LongOpenHashSet();
  private static int added, removed;

  public static void onSectionAdded(int x, int y, int z) {
    require(
        y >= -127 && y < 20 && active.add(SectionPos.asLong(x, y, z)),
        "duplicate or invalid section");
    added++;
  }

  public static void onSectionRemoved(int x, int y, int z) {
    require(active.remove(SectionPos.asLong(x, y, z)), "removing absent section");
    removed++;
  }

  private static final VerticalWindow.Sections sink =
      new VerticalWindow.Sections() {
        public void onSectionAdded(int x, int y, int z) {
          VerticalProbe.onSectionAdded(x, y, z);
        }

        public void onSectionRemoved(int x, int y, int z) {
          VerticalProbe.onSectionRemoved(x, y, z);
        }
      };

  static void run(ServerLevel level) throws ReflectiveOperationException {
    if (Boolean.getBoolean("descentprobe.render")) vanilla(level);
    if (Boolean.getBoolean("descentprobe.sodium")) sodium(level);
    int bottom = level.getMinSection();
    var w = new VerticalWindow(bottom, 20, 6, 256);
    w.add(0, 0);
    w.frame(new Vector3d(0, 64, 0), sink, -1);
    verify(0, 0, -4, 10);
    w.frame(new Vector3d(0, 64, 0), sink, 1);
    verify(0, 0, -2, 12);
    w.remove(0, 0, sink);
    require(active.isEmpty(), "moving window unload");
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.add(x, z);
    added = removed = 0;
    var camera = new Vector3d(-0.1, 64, -0.1);
    int frames = 0, peak = 0;
    do {
      int n = added;
      w.frame(camera, sink);
      peak = Math.max(peak, added - n);
      if (frames == 0)
        for (int x = -2; x <= 0; x++) for (int z = -2; z <= 0; z++) verify(x, z, -2, 10);
      require(++frames <= 50 && peak <= 268, "unbounded update or no progress");
    } while (active.size() != 625 * 13);
    require(added == 8125 && removed == 0, "initial population");
    System.out.println(
        "PROBE 625 columns, full "
            + 625 * level.getSectionsCount()
            + ", vertical "
            + active.size()
            + ", first fill frames "
            + frames
            + ", peak additions "
            + peak);
    added = removed = 0;
    for (int i = 0; i < 300; i++) w.frame(camera, sink);
    require(added + removed == 0, "stationary churn");
    camera.y = 63.9;
    for (int i = 0; i < 6; i++) w.frame(camera, sink);
    require(added == 625 && removed == 625, "overlap rebuilt");
    camera.y = -1000;
    w.frame(camera, sink);
    verify(-1, -1, -69, -57);
    // Cancel pending columns, including a remove and re-add in the same frame.
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.remove(x, z, sink);
    require(active.isEmpty(), "stale after unload");
    w.add(-1, -1);
    w.add(-1, -1);
    w.frame(camera, sink);
    verify(-1, -1, -69, -57);
    for (double y : new double[] {-0.01, -16, -16.01, -1999, -2100, 319.9, 390, 0}) {
      camera.y = y;
      w.frame(camera, sink);
      int center = Math.clamp((int) Math.floor(y / 16), bottom, 19);
      verify(-1, -1, Math.max(bottom, center - 6), Math.min(19, center + 6));
    }
    w.remove(-1, -1, sink);
    w.frame(camera, sink);
    require(active.isEmpty(), "resurrected section");
    travel(bottom);
    var shaft = new VerticalWindow(bottom, 20, 6, 256, 5);
    shaft.add(0, 0);
    shaft.add(3, 0);
    shaft.frame(new Vector3d(0, 0, 0), sink);
    verify(0, 0, -11, 6);
    verify(3, 0, -6, 6);
    shaft.frame(new Vector3d(49, 0, 0), sink);
    verify(3, 0, -11, 6);
    verify(0, 0, -6, 6);
    shaft.frame(new Vector3d(49, bottom * 16 + 1, 0), sink);
    verify(3, 0, bottom, bottom + 6);
    shaft.remove(0, 0, sink);
    shaft.remove(3, 0, sink);
    require(active.isEmpty(), "shaft leaked sections");
    System.out.println("PROBE nearby shaft extension, crossing and floor clamp");
  }

  // Change direction and destination faster than the far rings can drain.
  private static void travel(int bottom) {
    var random = new java.util.Random(212);
    for (int radius : new int[] {1, 6, 12, 32}) {
      var w = new VerticalWindow(bottom, 20, radius, 64);
      var camera = new Vector3d();
      for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) w.add(x, z);
      for (int i = 0; i < 300; i++) {
        int x = random.nextInt(-5, 6), z = random.nextInt(-5, 6);
        int center = random.nextInt(bottom, 20);
        camera.set(x * 16 + 1, center * 16 + 1, z * 16 + 1);
        int u = random.nextInt(-8, 9), v = random.nextInt(-8, 9);
        w.remove(u, v, sink);
        w.add(u, v);
        w.frame(camera, sink);
        for (int dx = -1; dx <= 1; dx++)
          for (int dz = -1; dz <= 1; dz++)
            verify(
                x + dx, z + dz, Math.max(bottom, center - radius), Math.min(19, center + radius));
      }
      camera.set(0, -1024, 0);
      for (int i = 0; i < 300; i++) w.frame(camera, sink);
      for (int x = -8; x <= 8; x++)
        for (int z = -8; z <= 8; z++) {
          verify(x, z, -64 - radius, -64 + radius);
          w.remove(x, z, sink);
        }
      require(active.isEmpty(), "stale after rapid travel");
    }
    System.out.println(
        "PROBE 1,200 rapid camera moves at four radii, near-first and final convergence");
  }

  private static void verify(int x, int z, int lo, int hi) {
    for (int y = -127; y < 20; y++)
      require(
          active.contains(SectionPos.asLong(x, y, z)) == (y >= lo && y <= hi),
          "incorrect vertical range");
  }

  private static void vanilla(ServerLevel level) throws ReflectiveOperationException {
    String path = "testmod.probe.client.renderer.";
    var area = Class.forName(path + "ViewArea");
    var graph = Class.forName(path + "SectionOcclusionGraph");
    var section = Class.forName(path + "chunk.SectionRenderDispatcher$RenderSection");
    var test = graph.getDeclaredMethod("getRelativeFrom", BlockPos.class, section, Direction.class);
    test.setAccessible(true);
    for (var world :
        new ServerLevel[] {
          level, level.getServer().getLevel(net.minecraft.world.level.Level.NETHER)
        }) {
      Object view = area.getConstructors()[0].newInstance(world, 12);
      Object g = graph.getConstructors()[0].newInstance(view);
      for (int i = -13; i <= 13; i++) {
        var p = new BlockPos(0, 16 * i, 0);
        var candidate = section.getConstructors()[0].newInstance(p);
        boolean visible = test.invoke(g, BlockPos.ZERO, candidate, Direction.UP) != null;
        require(
            visible == (Math.abs(i) <= (world == level ? 10 : 12)),
            "vanilla vertical distance " + i);
      }
      var side = section.getConstructors()[0].newInstance(new BlockPos(160, 0, 0));
      require(
          test.invoke(g, BlockPos.ZERO, side, Direction.EAST) != null, "horizontal limit changed");
    }
    System.out.println("PROBE vanilla vertical and horizontal distances, dimension fallback");
  }

  private static void sodium(ServerLevel level) throws ReflectiveOperationException {
    var type = Class.forName("net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager");
    var add = type.getMethod("onChunkAdded", int.class, int.class);
    var remove = type.getMethod("onChunkRemoved", int.class, int.class);
    var frame = type.getMethod("prepareFrame", Vector3dc.class);
    var manager = type.getConstructors()[0].newInstance(level, 12, null, null);
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) add.invoke(manager, x, z);
    require(active.isEmpty(), "Sodium column hook missing");
    added = removed = 0;
    int frames = 0;
    var camera = new Vector3d(0, -1000, 0);
    do {
      frame.invoke(manager, camera);
      require(++frames <= 60, "default window failed to converge");
      if (frames == 1)
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) verify(x, z, -75, -53);
    } while (active.size() != 625 * 21 + 9 * 2);
    require(added == 13143 && removed == 0, "default registration count");
    for (int x = -12; x <= 12; x++)
      for (int z = -12; z <= 12; z++)
        verify(x, z, Math.abs(x) <= 1 && Math.abs(z) <= 1 ? -75 : -73, -53);
    System.out.println(
        "PROBE Sodium defaults 10 + 2, " + added + " sections in " + frames + " frames");
    // Crossing a column transfers the two extra downward sections to the new neighborhood.
    frame.invoke(manager, new Vector3d(16, -1000, 0));
    verify(-1, 0, -73, -53);
    verify(2, 0, -75, -53);
    frame.invoke(manager, new Vector3d(0, 64, 0));
    verify(0, 0, -8, 14);
    int bottom = level.getMinSection();
    frame.invoke(manager, new Vector3d(0, level.getMinBuildHeight() + 1, 0));
    verify(0, 0, bottom, bottom + 10);
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) remove.invoke(manager, x, z);
    require(active.isEmpty(), "Sodium unload failed");
    for (int distance : new int[] {8, 10, 11, 16}) {
      manager = type.getConstructors()[0].newInstance(level, distance, null, null);
      add.invoke(manager, 0, 0);
      add.invoke(manager, 2, 0);
      frame.invoke(manager, new Vector3d(0, 0, 0));
      int radius = Math.min(distance, 10);
      verify(0, 0, -Math.min(distance, 12), radius);
      verify(2, 0, -radius, radius);
      remove.invoke(manager, 0, 0);
      remove.invoke(manager, 2, 0);
      require(active.isEmpty(), "Sodium capped window unload");
    }
    var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
    manager = type.getConstructors()[0].newInstance(nether, 12, null, null);
    add.invoke(manager, 0, 0);
    require(active.size() == nether.getSectionsCount(), "ordinary Nether changed");
    remove.invoke(manager, 0, 0);
    require(active.isEmpty(), "ordinary unload failed");
    System.out.println("PROBE Sodium add, camera, teleport, unload and dimension fallback");
  }
}
