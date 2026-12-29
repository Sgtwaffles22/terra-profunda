package descent.client;

import com.electronwill.nightconfig.core.CommentedConfig;
import descent.VerticalRender;
import descent.VerticalRender.Range;
import java.lang.reflect.Proxy;
import java.util.concurrent.locks.ReentrantLock;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.*;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforgespi.language.IModInfo;

public final class ViewProbe {
  private static void require(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  public static void main(String[] args) throws Exception {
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
    require(
        !descent.HorizonOptions.current().enabled()
            && descent.HorizonOptions.current().throttle()
            && descent.HorizonOptions.current().detail() == 25);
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
