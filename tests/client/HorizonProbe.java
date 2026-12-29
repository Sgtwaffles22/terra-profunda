package descent.client;

import com.seibel.distanthorizons.api.*;
import com.seibel.distanthorizons.core.config.Config;
import descent.*;

/**
 * Exercise real DH 3.5 entries in a disposable JVM. Only the platform capability query is stubbed.
 */
public final class HorizonProbe {
  public static void main(String[] args) throws Exception {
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
    a.update(HorizonOptions.DEFAULT, true, false);
    if (time.getValue() != .85) throw new AssertionError("recovery budget");
    a.update(HorizonOptions.DEFAULT, false, false);
    if (threads.getValue() != original
        || time.getApiValue() != null
        || holder.getApiValue() != null) throw new AssertionError("remote lease");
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
