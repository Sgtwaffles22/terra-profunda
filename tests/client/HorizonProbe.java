package descent.client;

import static com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan.*;

import com.seibel.distanthorizons.api.*;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.core.config.listeners.IConfigListener;
import com.seibel.distanthorizons.core.config.Config;
import descent.*;
import descenthorizons.Fields;
import descenthorizons.Heights;

/**
 * Exercise real DH 3.5 entries in a disposable JVM. Only the platform capability query is stubbed.
 */
public final class HorizonProbe {
  // Count repeat misses rather than assert machine-specific benchmark times.
  private static void cacheReuse() {
    for (int step : new int[] {2, 4, 8, 16}) {
      var heights = new Heights();
      for (int pass = 0; pass < 2; pass++)
        for (int i = -256; i < 256; i++)
          for (int j = -256; j < 256; j++) {
            int x = i * step, z = j * step, y = (i * 71 + j) & 255;
            if (pass == 0) heights.put(x, z, y);
            else if (heights.get(x, z) != y) throw new AssertionError("DH grid step " + step);
          }
    }
    for (boolean transpose : new boolean[] {false, true}) {
      var bed = Fields.forSampler(new Object()).forSource(new Object());
      int misses = 0;
      // Replay HadalOcean's 49 node reads per chunk across a 32 x 32 region.
      for (int i = -16; i < 16; i++)
        for (int j = -16; j < 16; j++)
          for (int k = 0; k < 49; k++) {
            int x = (transpose ? j : i) * 16 + (k % 7 - 1) * 4;
            int z = (transpose ? i : j) * 16 + (k / 7 - 1) * 4;
            int expected = x * 1024 + z;
            int y = bed.get(x, z);
            if (y == Fields.Grid.MISS) {
              misses++;
              bed.put(x, z, expected);
            } else if (y != expected) throw new AssertionError("stale ocean node on wrap");
          }
      int width = 32 * 4 + 3;
      if (misses != width * width) throw new AssertionError("repeated ocean nodes " + misses);
    }
    System.out.println("DH power-of-two grids and ocean node reuse in both directions passed");
  }

  private static void startup(DhAdapter bridge) {
    var plan = Config.Common.WorldGenerator.generatorPlan;
    var cap = Config.Common.WorldGenerator.surfaceRegenMaxDistancePercent;
    var savedPlan = plan.getTrueValue();
    double savedCap = cap.getTrueValue();
    var opt = HorizonOptions.DEFAULT;
    var world = new Object();
    if (savedPlan != SURFACE_THEN_CHUNKS || bridge.distance() != 256)
      throw new AssertionError("two-pass fixture");

    // Count raw writes, including same-value writes that would cause DH to reset its tree.
    var listener = new IConfigListener() {
      int changes;

      @Override
      public void onConfigValueSet() {
        ++changes;
      }
    };
    plan.addListener(listener);
    try {
      for (int i = 0; i < 8; ++i) {
        boolean busy = (i & 1) != 0;
        HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, bridge.distance(), busy, i >= 4);
        bridge.update(opt, true, busy);
        if (plan.getApiValue() != SURFACE_ONLY || plan.getTrueValue() != savedPlan
            || cap.getApiValue() != null || listener.changes != 1 || bridge.distance() != 256)
          throw new AssertionError("unstable preview " + bridge.detail());
      }

      // A filled close ring alone must not start the expensive second pass.
      HorizonProgress.tile(world, true, -32, -32, 64, (x, z) -> true);
      HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, false, false);
      bridge.update(opt, true, false);
      if (plan.get() != SURFACE_ONLY || listener.changes != 1)
        throw new AssertionError("early detail");
      HorizonProgress.tile(world, true, -64, -64, 128, (x, z) -> true);
      for (int i = 0; i <= 600; ++i) {
        HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, false, false);
        if (i % 20 != 0) continue;
        bridge.update(opt, true, false);
        if (listener.changes != 2 || plan.get() != savedPlan || plan.getApiValue() != null
            || cap.get() * 256 != 16 + 8 * (i / 100) || cap.getTrueValue() != savedCap
            || bridge.distance() != 256)
          throw new AssertionError("handoff tick " + i + " " + bridge.detail());
      }
      bridge.update(new HorizonOptions(false, 1, true, false, true, true, false, 60, 0, 2),
          true, false);
      if (plan.get() != SURFACE_ONLY || cap.getApiValue() != null)
        throw new AssertionError("explicit surface-only after coverage");
      bridge.release();

      HorizonProgress.tick(new Object(), 0, 0, 0, 0, 0, 12, 256, false, false);
      bridge.update(opt, false, false);
      bridge.update(new HorizonOptions(false, 1, true, false, true, true, false, 60, 25, 0),
          true, false);
      if (plan.getApiValue() != null || cap.getApiValue() != null || listener.changes != 4)
        throw new AssertionError("remote or unmanaged startup");
      for (var nativePlan : new EDhApiGeneratorPlan[] {CHUNKS_ONLY, SURFACE_ONLY, DISABLED}) {
        plan.setWithoutSaving(nativePlan);
        bridge.update(opt, true, false);
        if (plan.get() != nativePlan || plan.getApiValue() != null || cap.getApiValue() != null)
          throw new AssertionError("changed native plan " + nativePlan);
      }
      plan.setWithoutSaving(savedPlan);
      plan.setApiValue(CHUNKS_ONLY, "another mod");
      bridge.update(opt, true, false);
      if (plan.get() != CHUNKS_ONLY || cap.getApiValue() != null)
        throw new AssertionError("foreign plan overridden");
      plan.setApiValue(null, null);
      bridge.update(opt, true, false);
      if (plan.getApiValue() != SURFACE_ONLY) throw new AssertionError("new world did not restart");
      plan.setApiValue(SURFACE_ONLY, "another mod");
      bridge.release();
      if (plan.getApiValue() != SURFACE_ONLY || !"another mod".equals(plan.getApiUser()))
        throw new AssertionError("lost same-value plan takeover");
    } finally {
      plan.removeListener(listener);
      bridge.release();
      HorizonProgress.reset();
      plan.setApiValue(null, null);
      plan.setWithoutSaving(savedPlan);
    }
    System.out.println(
        "DH 256 preview lease, single handoff, detail recovery and plan ownership passed");
  }

  private static void staged(DhAdapter bridge) {
    var c = DhApi.Delayed.configs;
    var cap = Config.Common.WorldGenerator.surfaceRegenMaxDistancePercent;
    var time = c.multiThreading().threadRuntimeRatio();
    var threads = c.multiThreading().threadCount();
    var opt = HorizonOptions.DEFAULT;
    double saved = cap.getTrueValue();
    int distance = c.graphics().chunkRenderDistance().getValue();
    int[] poolChanges = {0};
    threads.addChangeListener(unused -> ++poolChanges[0]);
    bridge.update(opt, true, false, 0, false, false);
    int first = poolChanges[0];
    if (distance != 256 || cap.get() * distance != 16 || !bridge.detail().contains("16/64"))
      throw new AssertionError("starting detail " + bridge.detail());
    for (int i = 0; i <= 60; ++i) {
      bridge.update(opt, true, i == 30, i / 60., true, false);
      if (cap.get() * distance != 16 + 8 * (i / 10)
          || c.worldGenerator().GeneratorPlan().getApiValue() != null
          || c.graphics().chunkRenderDistance().getValue() != distance
          || cap.getTrueValue() != saved
          || poolChanges[0] != first)
        throw new AssertionError("staging " + i + " " + bridge.detail());
    }
    bridge.update(opt, true, true, 1, true, false);
    if (time.getValue() != .35) throw new AssertionError("stationary pressure");
    bridge.release();
    bridge.update(opt, true, false, 0, true, false);
    if (time.getValue() != .90) throw new AssertionError("stale pressure");
    // An external lease can adopt the same value. Never overwrite or clear it.
    time.setValue(.90, "another mod");
    cap.setApiValue(cap.get(), "another mod");
    bridge.update(opt, true, true, 1, false, false);
    bridge.release();
    if (!Double.valueOf(.90).equals(time.getApiValue())
        || !Double.valueOf(16. / 256).equals(cap.getApiValue()))
      throw new AssertionError("same-value takeover");
    time.clearValue();
    cap.setApiValue(null, null);
    cap.setWithoutSaving(.04);
    bridge.update(opt, true, false, 0, true, false);
    if (cap.get() != .04 || cap.getApiValue() != null) throw new AssertionError("native cap");
    bridge.release();
    cap.setWithoutSaving(saved);
    bridge.update(
        new HorizonOptions(false, 1, true, false, true, false, false, 60, 25, 2),
        true,
        true,
        1,
        true,
        false);
    if (time.getValue() != .85) throw new AssertionError("adaptive off");
    bridge.update(
        new HorizonOptions(false, 1, true, false, true, true, false, 60, 25, 0),
        true,
        false,
        0,
        true,
        false);
    if (time.getApiValue() != null || cap.getApiValue() != null || threads.getApiValue() != null)
      throw new AssertionError("DH default");
    bridge.update(
        new HorizonOptions(false, 1, true, false, true, true, false, 60, 0, 1),
        true,
        false,
        0,
        true,
        false);
    if (time.getValue() != .75
        || cap.getApiValue() != null
        || !bridge.detail().contains("surface only"))
      throw new AssertionError("surface-only economy");
    bridge.release();
    System.out.println(
        "DH staged 16 to 64, fixed pool, pressure, recovery, external ownership and native limits"
            + " passed");
  }

  public static void main(String[] args) throws Exception {
    cacheReuse();
    DhApi.Delayed.configs =
        (com.seibel.distanthorizons.api.interfaces.config.IDhApiConfig)
            Class.forName("com.seibel.distanthorizons.core.api.external.methods.config.DhApiConfig")
                .getField("INSTANCE")
                .get(null);
    var c = DhApi.Delayed.configs;
    var g = c.graphics();
    var holder = Config.Common.WorldGenerator.surfaceRegenMaxDistancePercent;
    System.out.println(
        "Base "
            + holder.getTrueValue()
            + " allow "
            + holder.getAllowApiOverride()
            + " graphics "
            + g.getBiomeBlending().getCanBeOverrodeByApi());
    Class.forName(
        "com.seibel.distanthorizons.core.config.eventHandlers.presets.ThreadPresetConfigEventHandler");
    var srv =
        com.seibel.distanthorizons.core.wrapperInterfaces.minecraft.IMinecraftSharedWrapper.class;
    com.seibel.distanthorizons.core.config.eventHandlers.WorldGenPlanConfigEventHandler.MC_SHARED =
        (com.seibel.distanthorizons.core.wrapperInterfaces.minecraft.IMinecraftSharedWrapper)
            java.lang.reflect.Proxy.newProxyInstance(
                srv.getClassLoader(), new Class[] {srv}, (p, m, a) -> true);
    var a = new DhAdapter();
    int distance = g.chunkRenderDistance().getValue();
    var threads = c.multiThreading().threadCount();
    int original = threads.getValue();
    var time = c.multiThreading().threadRuntimeRatio();
    a.update(HorizonOptions.DEFAULT, true, false);
    if (Math.abs(time.getValue() - .85) > 1e-6
        || holder.get() != .25
        || threads.getValue()
            != DistantWork.budget(2, Runtime.getRuntime().availableProcessors(), false).threads()
        || g.horizontalQuality().getApiValue() != null)
      throw new AssertionError("balanced defaults " + a.detail());
    a.update(HorizonOptions.DEFAULT, true, true);
    if (time.getValue() != .35) throw new AssertionError("stress budget");
    for (double expected : new double[] {.45, .55, .65, .75, .85, .90}) {
      a.update(HorizonOptions.DEFAULT, true, false, .5, true, false);
      if (time.getValue() != expected) throw new AssertionError("recovery budget " + a.detail());
    }
    a.update(HorizonOptions.DEFAULT, true, false, .5, false, false);
    if (time.getValue() != .85) throw new AssertionError("motion budget");
    a.update(HorizonOptions.DEFAULT, false, false);
    if (threads.getValue() != original
        || time.getApiValue() != null
        || holder.getApiValue() != null) throw new AssertionError("remote lease");
    startup(a);
    staged(a);
    for (var t :
        new HorizonOptions[] {
          new HorizonOptions(true, 1, true, true, true, true, false, 60, 25, 2),
          new HorizonOptions(true, 0, true, true, true, true, true, 60, 0, 3),
          new HorizonOptions(true, 3, true, true, true, true, false, 80, 100, 4)
        }) {
      a.update(t, true, true);
      if (g.chunkRenderDistance().getValue() != distance
          || c.multiThreading().threadRuntimeRatio().getValue() > .35)
        throw new AssertionError("distance or CPU cap");
      if (t.detail() == 0
          && !c.worldGenerator().GeneratorPlan().getValue().name().equals("SURFACE_ONLY"))
        throw new AssertionError("surface plan");
      if (t.detail() > 0 && holder.get() != t.detail() * .01)
        throw new AssertionError("detailed radius");
      System.out.println(
          a.detail()
              + " radius "
              + holder.get()
              + " time "
              + c.multiThreading().threadRuntimeRatio().getValue()
              + " blending "
              + g.getBiomeBlending().getValue()
              + " textures "
              + g.texture().texturesEnabled().getValue());
    }
    a.release();
    if (holder.getApiValue() != null
        || g.horizontalQuality().getApiValue() != null
        || c.multiThreading().threadRuntimeRatio().getApiValue() != null)
      throw new AssertionError();
    var blend = g.getBiomeBlending();
    blend.setValue(2, "another mod");
    a.update(HorizonOptions.DEFAULT, false, false);
    a.release();
    if (blend.getApiValue() != 2 || holder.getApiValue() != null)
      throw new AssertionError("foreign override or remote generation");
    blend.clearValue();
    System.out.println("DH profile overrides, multiplayer guard and cleanup passed");
  }
}
