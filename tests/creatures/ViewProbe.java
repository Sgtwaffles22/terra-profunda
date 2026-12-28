package descent.client;

import com.electronwill.nightconfig.core.CommentedConfig;
import descent.ClientPreferences;
import descent.HorizonOptions;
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
    var field = ClientPreferences.class.getDeclaredField("SPEC");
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
    require(
        !cfg.contains("shaftSections")
            && !cfg.contains("verticalSections")
            && !cfg.contains("sectionBudget"));
    require(HorizonOptions.current().equals(HorizonOptions.DEFAULT));
    var changed = new HorizonOptions(true, 2, true, false, false, true, true, 90, 50);
    changed.save();
    require(HorizonOptions.current().equals(changed));
    require(Horizons.policy(changed, true, false, false, -350, 0, 96).equals("cave"));
    require(Horizons.policy(changed, false, false, false, -300, 90, 96).equals("open"));
    require(
        Horizons.policy(HorizonOptions.DEFAULT, false, true, false, -130, 10, 96)
            .equals("submerged"));
    require(
        Horizons.policy(HorizonOptions.DEFAULT, false, false, true, 65, 90, 96).equals("ocean"));
    require(
        Horizons.busy(60, 35, 10, 0)
            && Horizons.busy(60, 90, 50, 0)
            && !Horizons.busy(60, 85, 20, 0));
    var water = new descent.OceanMask.Visibility(144, 75);
    require(ClientPreferences.save(water));
    spec.acceptConfig(storage);
    require(ClientPreferences.visibility().equals(water) && !ClientPreferences.save(water));
    require(
        water.strength(59, 75) == 0
            && water.strength(62, 75) > 0
            && water.strength(64, 75) > water.strength(62, 75));
    System.out.println("VIEW native distance, DH policy, config persistence and water fade passed");
  }
}
