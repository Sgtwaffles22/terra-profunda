package terra.client;

import com.electronwill.nightconfig.core.CommentedConfig;
import terra.FogOptions;
import terra.NetherView;
import terra.ShaftSight;
import terra.VerticalRender;
import terra.VerticalRender.Range;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.FogType;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.*;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforgespi.language.IModInfo;

public final class ViewProbe {
  private static void require(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  private static void deepCavern() {
    require(ViewScreen.backdrop(true, false) == 3344392);
    require(ViewScreen.backdrop(false, false) == 0);
    require(ViewScreen.backdrop(false, true) == 0 && ViewScreen.backdrop(true, true) == 0);
    var red = new FogOptions(0, 65, 176, 75);
    require(red.fade(true, -100, 192, 0).equals(new FogOptions.Fade(132, 176)));
    require(red.fade(false, 1, 192, 0) == null);
    System.out.println("NETHER red, black caves, impaired vision and 132 to 176 fade passed");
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
    var old = new FogOptions(176, 65, 128, 25);
    float far = old.fade(false, 64, 192, 0).end();
    require(far == 176 && far < roof - y);
    require(old.fade(true, -3, 192, 0).equals(new FogOptions.Fade(32, 128)));
    require(old.fade(false, 32, 192, 0).end() == 152);
    require(old.fade(false, 0, 192, 0).equals(old.fade(true, -1, 192, 0)));
    require(old.fade(false, Double.POSITIVE_INFINITY, 192, 0).end() == 176);
    for (boolean lower : new boolean[] {true, false}) {
      require(FogOptions.DEFAULT.fade(lower, 2, 192, 0) == null);
      require(new FogOptions(0, 65, 260, 60).fade(lower, 0, 192, 0) == null == !lower);
      require(new FogOptions(256, 65, 0, 60).fade(lower, 0, 192, 0) == null == lower);
      for (int d = 2; d <= 32; d++)
        for (int v = 0; v <= 32; v++) {
          float limit = (v == 0 ? d : Math.min(v, d)) * 16;
          var result = new FogOptions(512, 95, 512, 0).fade(lower, 32, 16 * d, v);
          require(result.start() >= 0 && result.start() < result.end() && result.end() < limit);
        }
    }
    require(new FogOptions(0, 65, 176, 50).fade(true, -1, 192, 0).end() == 176);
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
                (proxy, method, params) -> "terra");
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
    require(FogOptions.current().equals(FogOptions.DEFAULT));
    var wind = VerticalRender.wind();
    require(wind.equals(new VerticalRender.Wind(200, 100)));
    require(AlpineWeather.band(200, wind, 0) == 0 && AlpineWeather.band(350, wind, 0) == 1);
    require(AlpineWeather.band(500, wind, 0) == 2 && AlpineWeather.band(500, wind, 1) == 3);
    for (int k = 0; k <= 3000; k++) {
      float total = 0;
      int tracks = 0;
      for (int j = 0; j < 4; j++) {
        float gain = AlpineWeather.weight(k * .001f, j);
        total += gain * gain;
        if (gain > 0) tracks++;
      }
      require(Math.abs(total - 1) < .00001 && tracks >= 1 && tracks <= 2);
    }
    System.out.println("ALPINE 3001 wind blends passed");
    float lastWind = 0;
    for (int y = 144; y <= 767; y++) {
      float power = AlpineWeather.strength(y, wind);
      require(power >= lastWind && power <= 1 && (y > 200) == (power > 0));
      lastWind = power;
    }
    require(lastWind == 1 && AlpineWeather.strength(500, new VerticalRender.Wind(200, 0)) == 0);
    var customWind = new VerticalRender.Wind(320, 50);
    require(
        AlpineWeather.strength(300, customWind) == 0
            && AlpineWeather.strength(500, customWind) == .5f);
    require(
        VerticalRender.save(
            VerticalRender.current(),
            VerticalRender.visibility(),
            VerticalRender.dive(),
            FogOptions.current(),
            customWind));
    spec.acceptConfig(storage);
    require(VerticalRender.wind().equals(customWind));
    var fog = new FogOptions(0, 65, 160, 35);
    require(
        VerticalRender.save(
            VerticalRender.current(), VerticalRender.visibility(), VerticalRender.dive(), fog));
    spec.acceptConfig(storage);
    require(FogOptions.current().equals(fog));
    cfg.remove("fog.caveDistance");
    spec.correct(cfg);
    spec.acceptConfig(storage);
    require(FogOptions.current().equals(fog));
    require(VerticalRender.wind().equals(customWind));
    require(
        VerticalRender.save(
            VerticalRender.current(),
            VerticalRender.visibility(),
            VerticalRender.dive(),
            fog,
            wind));
    for (int h : new int[] {180, 198, 216, 224, 240, 287, 288, 360}) {
      var root = new ViewScreen(null);
      root.width = 320;
      root.height = h;
      root.init();
      WorldMenuProbe.layout(root);
      for (var page : java.util.List.of(new WeatherScreen(root), new FogScreen(root))) {
        page.width = 320;
        page.height = h;
        page.getClass().getDeclaredMethod("init").invoke(page);
        WorldMenuProbe.layout(page);
      }
    }
    var parent = new ViewScreen(null);
    parent.width = 320;
    parent.height = 240;
    parent.init();
    WorldMenuProbe.layout(parent);
    var weather = new WeatherScreen(parent);
    weather.width = 320;
    weather.height = 240;
    weather.init();
    WorldMenuProbe.layout(weather);
    require(weather.draft().equals(terra.Atmosphere.DEFAULT));
    var intensity = (Steps) weather.children().get(5);
    intensity.onClick(intensity.getX() + 1, intensity.getY() + 3);
    require(weather.draft().whiteout() == 0 && parent.weather.whiteout() == 65);
    var settings = new terra.Atmosphere(17, 24, 36, 48);
    require(
        VerticalRender.save(
            VerticalRender.current(),
            VerticalRender.visibility(),
            VerticalRender.dive(),
            fog,
            wind,
            settings));
    spec.acceptConfig(storage);
    require(terra.Atmosphere.current().equals(settings) && VerticalRender.wind().equals(wind));
    require(
        VerticalRender.save(
            VerticalRender.current(),
            VerticalRender.visibility(),
            VerticalRender.dive(),
            fog,
            wind,
            terra.Atmosphere.DEFAULT));
    require(
        AlpineWeather.squall(120, 1, 100) == 1
            && AlpineWeather.squall(120, .7f, 100) == 0
            && AlpineWeather.squall(120, 1, 0) == 0);
    require(
        AlpineWeather.squall(240, 1, 100) == 0
            && AlpineWeather.squall(0, 1, 100) == 0
            && AlpineWeather.squall(30, 1, 100) == .5f);
    require(Float.isInfinite(AlpineWeather.squallDistance(0)));
    require(AlpineWeather.squallDistance(1) == 24 && AlpineWeather.squallDistance(.5f) == 36);
    require(AlpineWeather.stormFog() == 0);
    System.out.println(
        "ALPINE weather draft, independent settings, saved values, whiteout ramp and limits"
            + " passed");
    var dialog = new FogScreen(parent);
    dialog.width = 320;
    dialog.height = 240;
    dialog.init();
    WorldMenuProbe.layout(dialog);
    var cave = (Steps) dialog.children().get(0);
    var percent = (Steps) dialog.children().get(1);
    require(!percent.active && dialog.draft().equals(fog));
    cave.onClick(cave.getX() + 130, cave.getY() + 5);
    require(percent.active && dialog.draft().caves() == 256);
    percent.keyPressed(262, 0, 0);
    require(dialog.draft().caveStart() == 66 && dialog.draft().nether() == 160);
    cave.onClick(cave.getX() + 4, cave.getY() + 5);
    require(!percent.active && dialog.draft().caves() == 0);
    require(parent.fog.equals(fog) && FogOptions.current().equals(fog));
    require(
        VerticalRender.save(
            VerticalRender.current(),
            VerticalRender.visibility(),
            VerticalRender.dive(),
            FogOptions.DEFAULT));
    spec.acceptConfig(storage);
    require(FogOptions.current().equals(FogOptions.DEFAULT));
    for (int w : new int[] {320, 426, 640, 1280}) {
      for (boolean show : new boolean[] {false, true}) {
        var menu = new PauseScreen(show);
        menu.width = w;
        menu.height = 240;
        var widgets = new ArrayList<GuiEventListener>();
        widgets.add(
            Button.builder(Component.empty(), b -> {}).bounds(w / 2 - 102, 45, 204, 180).build());
        widgets.add(
            Button.builder(Component.empty(), b -> {}).bounds(w - 120, 213, 116, 24).build());
        PauseShortcut.add(new ScreenEvent.Init.Post(menu, widgets, widgets::add, widgets::remove));
        require(widgets.size() == (show ? 3 : 2));
        if (show) {
          Button button = (Button) widgets.getLast();
          require(button.getX() >= 0 && button.getRight() <= w && button.getBottom() <= 240);
          require(
              button.getRight() <= w / 2 - 102
                  || button.getX() >= w / 2 + 102
                  || button.getBottom() <= 45);
          require(button.getRight() <= w - 120 || button.getBottom() <= 213);
        }
      }
    }
    System.out.println(
        "FOG vanilla, custom, independent, limits, transition, save, draft and pause shortcuts"
            + " passed");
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
        !terra.HorizonOptions.current().enabled()
            && terra.HorizonOptions.current().throttle()
            && terra.HorizonOptions.current().detail() == 25
            && terra.HorizonOptions.current().oceanFloorLimit());
    var unlimited =
        new terra.HorizonOptions(false, 1, true, false, true, true, false, 60, 25, 0, false);
    unlimited.save();
    spec.acceptConfig(storage);
    require(terra.HorizonOptions.current().equals(unlimited));
    cfg.remove("distantHorizons.oceanFloorLimit");
    spec.correct(cfg);
    spec.acceptConfig(storage);
    require(terra.HorizonOptions.current().oceanFloorLimit());
    require(
        !terra.HorizonOptions.current().enabled()
            && terra.HorizonOptions.current().work() == 0);
    terra.HorizonOptions.DEFAULT.save();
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
    var water = new terra.OceanMask.Visibility(144, 75);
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
