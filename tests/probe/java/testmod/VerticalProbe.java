package testmod;

import static testmod.Probe.require;

import descent.NetherView;
import descent.VerticalWindow;
import descent.client.DiveLight;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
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
    cavernFog(path);
    boundary(path, level);
    lightmap(path, level.dimensionType());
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
            visible == (Math.abs(i) <= 12),
            "vanilla vertical distance " + i);
      }
      var side = section.getConstructors()[0].newInstance(new BlockPos(160, 0, 0));
      require(
          test.invoke(g, BlockPos.ZERO, side, Direction.EAST) != null, "horizontal limit changed");
    }
    System.out.println("PROBE vanilla vertical and horizontal distances, dimension fallback");
  }

  // Invoke the transformed OverworldEffects methods on the isolated renderer fixture.
  private static void cavernFog(String path) throws ReflectiveOperationException {
    var type = Class.forName(path + "DimensionSpecialEffects$OverworldEffects");
    var effects = type.getConstructor().newInstance();
    var foggy = type.getMethod("isFoggyAt", int.class, int.class);
    var color = type.getMethod("getBrightnessDependentFogColor", Vec3.class, float.class);
    var input = new Vec3(.4, .6, .8);
    NetherView.reset();
    try {
      var daylight = color.invoke(effects, input, .5f);
      require(!(boolean) foggy.invoke(effects, -17, 32), "unexpected Overworld fog");
      NetherView.setCavern(true);
      require((boolean) foggy.invoke(effects, -17, 32), "missing cavern fog");
      require(!NetherView.active() && daylight.equals(color.invoke(effects, input, .5f)),
          "cavern enabled Nether effects");
      NetherView.setCavern(false);
      require(!(boolean) foggy.invoke(effects, -17, 32), "fog persisted outside cavern");
      NetherView.setCavern(true);
      NetherView.reset();
      require(!(boolean) foggy.invoke(effects, -17, 32), "fog survived reset");
    } finally {
      NetherView.reset();
    }
    System.out.println("PROBE cavern fog on, off and reset with normal Overworld brightness");
  }

  private static float skyRead, blockRead;

  public static void onLight(float sky, float block) {
    skyRead = sky;
    blockRead = block;
  }

  // Test inside and outside the actual threshold while the camera state is active.
  private static void boundary(String path, ServerLevel level) throws ReflectiveOperationException {
    var lightType = Class.forName(path + "LightTexture");
    var light = lightType.getConstructor().newInstance();
    var update = lightType.getMethod(
        "updateLightTexture", DimensionType.class, int.class, int.class, int.class);
    var brightness = lightType.getMethod("getBrightness", DimensionType.class, int.class);
    var fog = Class.forName(path + "DimensionSpecialEffects$OverworldEffects");
    var effects = fog.getConstructor().newInstance();
    var foggy = fog.getMethod("isFoggyAt", int.class, int.class);
    var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
    int top = descent.api.NetherRegion.top(level);
    int mismatches = 0;
    try {
      for (int y : new int[]{top + 1, top, top - 7, top + 1, top}) {
        var pos = new BlockPos(32, y, 832);
        NetherView.update(level, pos);
        require(NetherView.active() == (y <= top), "wrong Nether boundary");
        require((boolean) foggy.invoke(effects, 32, 832) == (y <= top), "Nether fog changed");
        for (int sky = 0; sky < 16; ++sky) {
          for (int block = 0; block < 16; ++block) {
            update.invoke(light, level.dimensionType(), block, sky, 0xff806040);
            if (block == 0 && sky == 0)
              System.out.println("PROBE Y " + y + " dark sky " + skyRead + " block " + blockRead);
            if (skyRead != (float) brightness.invoke(null, level.dimensionType(), sky)
                || blockRead != (float) brightness.invoke(null, level.dimensionType(), block))
              ++mismatches;
            require(pixels[sky * 16 + block] == 0xff806040, "unexpected underwater attenuation");
          }
        }
      }
      NetherView.update(nether, new BlockPos(32, 70, 832));
      require(!NetherView.active(), "standalone Nether incorrectly overridden");
      update.invoke(light, nether.dimensionType(), 0, 0, 0xff806040);
      System.out.println("PROBE standalone Nether dark sky " + skyRead + " block " + blockRead);
      require(skyRead == nether.dimensionType().ambientLight() && blockRead == skyRead,
          "standalone Nether lighting changed");
      require(mismatches == 0, "integrated Nether light mismatch count " + mismatches);
    } finally {
      NetherView.reset();
    }
    System.out.println("PROBE light continuity, 1280 comparisons, fog and standalone Nether passed");
  }

  private static final int[] pixels = new int[16 * 16];

  public static void onPixel(int block, int sky, int abgr) {
    pixels[sky * 16 + block] = abgr;
  }

  private static void lightmap(String path, DimensionType dimension)
      throws ReflectiveOperationException {
    var type = Class.forName(path + "LightTexture");
    var light = type.getConstructor().newInstance();
    var update =
        type.getMethod("updateLightTexture", DimensionType.class, int.class, int.class, int.class);
    int color = 0xffc08040;
    try {
      DiveLight.setStrength(1);
      for (int sky = 0; sky < 16; sky++) {
        for (int block = 0; block < 16; block++) {
          float ambient = (float) update.invoke(light, dimension, block, sky, color);
          if (sky == 0)
            require(ambient == dimension.ambientLight(), "dive changed dimension brightness");
          int pixel = pixels[sky * 16 + block];
          require(pixel == DiveLight.pixel(block, color), "incorrect lightmap pixel or axes");
          if (block == 0) {
            require((pixel >>> 24) == 255, "dive changed lightmap alpha");
            for (int shift = 0; shift < 24; shift += 8)
              require(((pixel >>> shift) & 255) < 32, "dive still bright");
          }
          if (block >= 12) require(pixel == color, "dive dimmed a light source");
        }
      }
    } finally {
      DiveLight.setStrength(0);
    }
    update.invoke(light, dimension, 0, 15, color);
    require(pixels[15 * 16] == color, "dive light persisted after reset");
    System.out.println("PROBE dive lightmap 256 pixels, preserved block light 12–15, reset");
  }

  private static void optIn(Object manager, ServerLevel level, int distance)
      throws ReflectiveOperationException {
    var field = manager.getClass().getDeclaredField("descent$window");
    field.setAccessible(true);
    require(field.get(manager) == null, "Sodium overridden by default");
    var factory = descent.VerticalRender.class.getDeclaredMethod("window",
        net.minecraft.world.level.Level.class, int.class, descent.VerticalRender.Range.class, int.class);
    factory.setAccessible(true);
    field.set(manager, factory.invoke(null, level, distance, new descent.VerticalRender.Range(10, 2), 256));
    ((VerticalWindow) field.get(manager)).undergroundRange(distance);
  }

  private static void sodium(ServerLevel level) throws ReflectiveOperationException {
    var type = Class.forName("net.caffeinemc.mods.sodium.client.render.chunk.RenderSectionManager");
    var add = type.getMethod("onChunkAdded", int.class, int.class);
    var remove = type.getMethod("onChunkRemoved", int.class, int.class);
    var frame = type.getMethod("prepareFrame", Vector3dc.class);
    var manager = type.getConstructors()[0].newInstance(level, 12, null, null);

    add.invoke(manager, 0, 0);
    require(active.size() == level.getSectionsCount(), "Sodium default clipped");
    remove.invoke(manager, 0, 0);
    require(active.isEmpty(), "default unload");
    optIn(manager, level, 12);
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
    } while (active.size() != 565 * 21 + 9 * 2);
    require(added == 11883 && removed == 0, "default registration count");
    for (int x = -12; x <= 12; x++)
      for (int z = -12; z <= 12; z++)
        if (x * x + z * z <= 14 * 14)
          verify(x, z, Math.abs(x) <= 1 && Math.abs(z) <= 1 ? -75 : -73, -53);
        else verify(x, z, 0, -1);
    System.out.println(
        "PROBE Sodium opt-in 10 + 2, " + added + " sections in " + frames + " frames");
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
      optIn(manager, level, distance);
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
    pit(level, type, add, remove, frame);
    var nether = level.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
    manager = type.getConstructors()[0].newInstance(nether, 12, null, null);
    add.invoke(manager, 0, 0);
    require(active.size() == nether.getSectionsCount(), "ordinary Nether changed");
    remove.invoke(manager, 0, 0);
    require(active.isEmpty(), "ordinary unload failed");
    System.out.println("PROBE Sodium add, camera, teleport, unload and dimension fallback");
  }

  private static void pit(
      ServerLevel level,
      Class<?> type,
      java.lang.reflect.Method add,
      java.lang.reflect.Method remove,
      java.lang.reflect.Method frame)
      throws ReflectiveOperationException {
    var root = "net.caffeinemc.mods.sodium.client.render.";
    var camera = Class.forName(root + "viewport.CameraTransform");
    var section = Class.forName(root + "chunk.RenderSection");
    var culler = Class.forName(root + "chunk.occlusion.OcclusionCuller");
    var distance = culler.getDeclaredMethod("isWithinRenderDistance", camera, section, float.class);
    distance.setAccessible(true);
    var eye =
        camera
            .getConstructor(double.class, double.class, double.class)
            .newInstance(0.5, 109.5, 0.5);
    var make = section.getConstructor(int.class, int.class, int.class);
    var floor = make.newInstance(0, -1539 >> 4, 0);
    var projection = Class.forName("testmod.probe.client.renderer.GameRenderer");
    var renderer = projection.getConstructor(float.class).newInstance(192f);
    var far = projection.getMethod("getDepthFar");
    require(!(boolean) distance.invoke(null, eye, floor, 512f), "original culling");
    require((float) far.invoke(renderer) == 768f, "original far clip");
    var manager = type.getConstructors()[0].newInstance(level, 32, null, null);
    var field = type.getDeclaredField("descent$window");
    field.setAccessible(true);
    var factory =
        descent.VerticalRender.class.getDeclaredMethod(
            "window",
            net.minecraft.world.level.Level.class,
            int.class,
            descent.VerticalRender.Range.class,
            int.class);
    factory.setAccessible(true);
    int min = level.getMinSection();
    field.set(
        manager,
        factory.invoke(null, level, 32, new descent.VerticalRender.Range(32, 16, false), 256));
    for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) add.invoke(manager, x, z);
    added = removed = 0;
    var pos = new Vector3d(.5, 109.5, .5);
    frame.invoke(manager, pos);
    verify(0, 0, min, 19);
    require((boolean) distance.invoke(null, eye, floor, 512f), "floor culled");
    require(
        (boolean) distance.invoke(null, eye, make.newInstance(9, min, 9), 512f),
        "wide pit floor culled");
    require(
        !(boolean) distance.invoke(null, eye, make.newInstance(34, min, 0), 512f),
        "horizontal leak");
    require(!(boolean) distance.invoke(null, eye, make.newInstance(0, 45, 0), 512f), "upward leak");
    require((float) far.invoke(renderer) > 2352, "projection");
    require(
        descent.ShaftSight.extend(192, descent.ShaftSight.blend(65), 2400) > 2352
            && descent.ShaftSight.blend(0) == 0,
        "fog range");
    int frames = 1;
    while (active.size() < 65 * 65 * level.getSectionsCount()) {
      int before = added;
      frame.invoke(manager, pos);
      require(
          added - before <= 256 + level.getSectionsCount() && ++frames <= 2300,
          "unbounded pit work");
    }
    int count = added;
    for (int i = 0; i < 100; i++) frame.invoke(manager, pos);
    require(count == added && removed == 0, "stationary pit churn");
    System.out.println(
        "PROBE 32 chunks full depth "
            + count
            + " sections, "
            + frames
            + " frames, stationary churn 0");
    for (int x = -32; x <= 32; x++)
      for (int z = -32; z <= 32; z++) {
        verify(x, z, min, 19);
        remove.invoke(manager, x, z);
      }
    require(active.isEmpty(), "pit unload");
    field.set(
        manager, factory.invoke(null, level, 32, new descent.VerticalRender.Range(32, 16), 256));
    for (int x = -32; x <= 32; x++) for (int z = -32; z <= 32; z++) add.invoke(manager, x, z);
    added = removed = frames = 0;
    int detail = 9 * level.getSectionsCount() + (65 * 65 - 9) * 28;
    while (active.size() < detail) {
      frame.invoke(manager, pos);
      if (frames == 0) verify(0, 0, min, 19);
      require(++frames <= 500, "adaptive convergence");
    }
    require(descent.ShaftSight.adaptive && descent.ShaftSight.floor == -128, "detail cutoff");
    require(added == detail && removed == 0 && detail < count / 4, "adaptive registration");
    for (int i = 0; i < 100; i++) frame.invoke(manager, pos);
    require(added == detail && removed == 0, "stationary adaptive churn");
    System.out.println(
        "PROBE Adaptive 32 chunks "
            + added
            + " sections, "
            + frames
            + " frames, stationary churn 0");
    pos.x = 16.5;
    for (int i = 0; i < 6; i++) frame.invoke(manager, pos);
    verify(2, 0, min, 19);
    verify(-1, 0, -8, 19);
    pos.y = -1539.5;
    for (int i = 0; i < 1500; i++) frame.invoke(manager, pos);
    verify(1, 0, min, -65);
    verify(8, 8, -112, -65);
    pos.y = level.getMinBuildHeight() + 1;
    for (int i = 0; i < 1500; i++) frame.invoke(manager, pos);
    for (int x = -32; x <= 32; x++)
      for (int z = -32; z <= 32; z++) {
        verify(x, z, min, min + 32);
        remove.invoke(manager, x, z);
      }
    require(active.isEmpty(), "adaptive unload");

    type.getConstructors()[0].newInstance(level, 12, null, null);
    require(
        !(boolean) distance.invoke(null, eye, floor, 512f) && (float) far.invoke(renderer) == 768f,
        "pit mode leaked");
    System.out.println(
        "PROBE full pit 65x65 from Y 109 past -1539 to "
            + min * 16
            + ", Sodium culling, far clip, fog math, horizontal cap, reset");
  }
}
