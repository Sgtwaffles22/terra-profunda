package descent;

import net.minecraft.world.level.Level;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClientPreferences {
  private static final ModConfigSpec SPEC;
  private static final ModConfigSpec.IntValue WATER_DEPTH, DARKNESS;

  static {
    var b = new ModConfigSpec.Builder();
    WATER_DEPTH =
        b.comment("Ocean backdrop depth. Tint starts halfway down.")
            .defineInRange("oceanVisibility", 96, 48, 160);
    DARKNESS =
        b.comment("Strength of the ocean tint.").defineInRange("oceanDarkness", 100, 25, 150);
    HorizonOptions.configure(b);
    SPEC = b.build();
  }

  private ClientPreferences() {}

  static void register(ModContainer c) {
    c.registerConfig(ModConfig.Type.CLIENT, SPEC, "long-descent-client.toml");
  }

  static void savePreferences() {
    SPEC.save();
  }

  public static boolean loaded() {
    return SPEC.isLoaded();
  }

  public static OceanMask.Visibility visibility() {
    return loaded()
        ? new OceanMask.Visibility(WATER_DEPTH.get(), DARKNESS.get())
        : OceanMask.Visibility.DEFAULT;
  }

  public static boolean save(OceanMask.Visibility view) {
    if (!loaded() || view.equals(visibility())) return false;
    WATER_DEPTH.set(view.depth());
    DARKNESS.set(view.darkness());
    SPEC.save();
    return true;
  }

  public static boolean applies(Level level) {
    return level != null
        && level.dimension() == Level.OVERWORLD
        && Depth.matches(level)
        && Depth.supported(level.getMinBuildHeight());
  }
}
