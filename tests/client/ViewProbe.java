package descent.client;

import com.electronwill.nightconfig.core.CommentedConfig;
import descent.NetherView;
import descent.ShaftSight;
import descent.VerticalRender;
import descent.VerticalRender.Range;
import java.lang.reflect.Proxy;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.world.level.material.FogType;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.*;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforgespi.language.IModInfo;

public final class ViewProbe {
  private static void require(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  private static void deepCavern() {
    int y = -1738, roof = y + 260;
    require(ViewScreen.dryCavern(y, FogType.NONE, roof, 0, false));
    require(ViewScreen.dryCavern(-1900, FogType.NONE, roof, 0, false));
    require(!ViewScreen.dryCavern(y, FogType.NONE, roof, 1, false));
    require(!ViewScreen.dryCavern(y, FogType.NONE, y, 0, false));
    require(ViewScreen.dryCavern(-45, FogType.NONE, 70, 0, true));
    require(ViewScreen.dryCavern(48, FogType.NONE, 85, 0, true));
    require(!ViewScreen.dryCavern(65, FogType.NONE, 85, 0, false));
    require(!ViewScreen.dryCavern(65, FogType.NONE, 71, 0, true));
    require(!ViewScreen.dryCavern(48, FogType.NONE, 85, 5, true));
    for (var fluid : FogType.values())
      if (fluid != FogType.NONE) require(!ViewScreen.dryCavern(y, fluid, roof, 0, false));
    float far = ViewScreen.caveFar(192, 0);
    require(far == 176 && far < roof - y && ViewScreen.caveFar(192, 6) == 80);
    require(ViewScreen.caveFar(32, 32) == 24 && ViewScreen.caveFar(192, 1) == 12);
    require(ShaftSight.extend(far, ShaftSight.blend(-90), ShaftSight.FAR) == far);
    require(ShaftSight.extend(far, ShaftSight.blend(90), ShaftSight.FAR) == ShaftSight.FAR);
    NetherView.setCavern(true);
    require(NetherView.cavern() && !NetherView.active() && Horizons.skip());
    NetherView.reset();
    require(!NetherView.cavern() && !Horizons.skip());
    System.out.println("CAVERN roof, open shafts, fluids, fog distances and camera reset passed");
  }

  public static void main(String[] args) throws Exception {
    deepCavern();
    var field = VerticalRender.class.getDeclaredField("SPEC");
    field.setAccessible(true);
    var spec = (ModConfigSpec) field.get(null);
    var cfg = CommentedConfig.inMemory();
    spec.correct(cfg);
    // Exercise NeoForge's own in-memory save path, without a game directory.
    var info =
        (IModInfo)
            Proxy.newProxyInstance(
                IModInfo.class.getClassLoader(),
                new Class<?>[] {IModInfo.class},
                (proxy, method, params) -> "descent");
    var container =
        new ModContainer(info) {
          public net.neoforged.bus.api.IEventBus getEventBus() {
            return null;
          }
        };
    var modCtor =
        ModConfig.class.getDeclaredConstructor(
            ModConfig.Type.class,
            IConfigSpec.class,
            ModContainer.class,
            String.class,
            ReentrantLock.class);
    modCtor.setAccessible(true);
    var config =
        modCtor.newInstance(
            ModConfig.Type.CLIENT, spec, container, "test.toml", new ReentrantLock());
    var loaded =
        Class.forName("net.neoforged.fml.config.LoadedConfig")
            .getDeclaredConstructor(
                CommentedConfig.class, java.nio.file.Path.class, ModConfig.class);
    loaded.setAccessible(true);
    var storage = (IConfigSpec.ILoadedConfig) loaded.newInstance(cfg, null, config);
    spec.acceptConfig(storage);
    require(VerticalRender.current().equals(new Range(0, 2)));
    require(VerticalRender.dive().equals(VerticalRender.Dive.DEFAULT));
    var silent = new VerticalRender.Dive(true, false);
    require(VerticalRender.save(VerticalRender.current(), VerticalRender.visibility(), silent));
    spec.acceptConfig(storage);
    require(VerticalRender.dive().equals(silent));
    require(!VerticalRender.save(VerticalRender.current()));
    cfg.remove("deepOceanCalls");
    cfg.remove("oceanDiveFade");
    spec.correct(cfg);
    spec.acceptConfig(storage);
    require(VerticalRender.dive().equals(VerticalRender.Dive.DEFAULT));
    require(
        !descent.HorizonOptions.current().enabled()
            && descent.HorizonOptions.current().throttle()
            && descent.HorizonOptions.current().detail() == 25
            && descent.HorizonOptions.current().oceanFloorLimit());
    var unlimited =
        new descent.HorizonOptions(false, 1, true, false, true, true, false, 60, 25, 0, false);
    unlimited.save();
    spec.acceptConfig(storage);
    require(descent.HorizonOptions.current().equals(unlimited));
    cfg.remove("distantHorizons.oceanFloorLimit");
    spec.correct(cfg);
    spec.acceptConfig(storage);
    require(descent.HorizonOptions.current().oceanFloorLimit());
    require(
        !descent.HorizonOptions.current().enabled()
            && descent.HorizonOptions.current().work() == 0);
    descent.HorizonOptions.DEFAULT.save();
    require(!VerticalRender.current().fullDepth());
    int[] values = {0, 2};
    for (int i = 0; i < 2; i++) {
      int slot = i, max = i == 0 ? 32 : 16;
      var slider = new ViewScreen.Slider(5, 10, i == 1, values[i], n -> values[slot] = n);
      for (int n = 0; n <= max; n++) {
        slider.onClick(9 + 252.0 * n / max, 15);
        require(values[i] == n);
      }
      slider.keyPressed(263, 0, 0);
      require(values[i] == max - 1);
      slider.keyPressed(262, 0, 0);
      require(values[i] == max);
      require(slider.mouseDragged(135, 15, 0, -126, 0));
      require(values[i] == max / 2);
    }
    require(VerticalRender.current().equals(VerticalRender.DEFAULTS));
    var changed = new Range(values[0], values[1]);
    require(VerticalRender.save(changed) && !VerticalRender.save(changed));
    require(
        cfg.getInt("sectionBudget") == 256
            && cfg.getInt("verticalSections") == 16
            && cfg.getInt("shaftSections") == 8);
    spec.acceptConfig(storage);
    require(VerticalRender.current().equals(changed));
    require(
        changed.above(18) == 16 && changed.below(18, true) == 18 && changed.below(18, false) == 16);
    require(new Range(0, 12).below(12, true) == 12);
    require(!new Range(0, 16).fullDepth() && !new Range(32, 15).fullDepth());
    require(VerticalRender.save(new Range(32, 16)));
    spec.acceptConfig(storage);
    require(VerticalRender.current().fullDepth() && VerticalRender.current().adaptive());
    require(VerticalRender.save(new Range(32, 16, false)));
    spec.acceptConfig(storage);
    require(VerticalRender.current().fullDepth() && !VerticalRender.current().adaptive());
    require(VerticalRender.save(VerticalRender.DEFAULTS));
    var water = new descent.OceanMask.Visibility(144, 75);
    require(VerticalRender.save(VerticalRender.DEFAULTS, water));
    spec.acceptConfig(storage);
    require(
        VerticalRender.visibility().equals(water)
            && !VerticalRender.save(VerticalRender.DEFAULTS, water));
    require(
        water.strength(59, 75) == 0
            && water.strength(62, 75) > 0
            && water.strength(64, 75) > water.strength(62, 75));
    System.out.println(
        "VIEW both sliders, keyboard, staged edits, persistence, limits and defaults passed");
  }
}
