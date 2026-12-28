package descent;

import com.mojang.logging.LogUtils;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Read once per renderer construction. Never change the level's real height or chunk tickets. */
public final class VerticalRender {
  private static final int DEFAULT_RADIUS = 10;
  private static final int DEFAULT_SHAFT = 2;
  private static final int DEFAULT_BUDGET = 256;
  private static final ModConfigSpec SPEC;
  private static final ModConfigSpec.IntValue RADIUS, BUDGET, SHAFT;

  static {
    var builder = new ModConfigSpec.Builder();
    RADIUS =
        builder
            .comment(
                "Terrain sections above and below the camera in the Long Descent Overworld.",
                "Each section is 16 blocks. Zero restores the normal renderer. Restart after"
                    + " editing.")
            .defineInRange("verticalSections", DEFAULT_RADIUS, 0, 32);
    BUDGET =
        builder
            .comment(
                "Approximate Sodium section additions and removals per frame.",
                "Nearby columns and chunk unloads take priority. Increase for faster terrain"
                    + " catch-up.")
            .defineInRange("sectionBudget", DEFAULT_BUDGET, 64, 4096);
    SHAFT =
        builder
            .comment(
                "Extra sections below the camera in the nearest 3 by 3 Sodium columns for open"
                    + " shafts.",
                "Capped by horizontal distance. Zero keeps the standard range. Restart after"
                    + " editing.")
            .defineInRange("shaftSections", DEFAULT_SHAFT, 0, 16);
    SPEC = builder.build();
  }

  static void register(ModContainer container) {
    container.registerConfig(ModConfig.Type.CLIENT, SPEC, "long-descent-client.toml");
  }

  public interface View {
    int descent$verticalDistance();
  }

  public static int radius(Level level) {
    if (level == null
        || level.dimension() != Level.OVERWORLD
        || !descent.Depth.matches(level)
        || !Depth.supported(level.getMinBuildHeight())
        || level.getMaxSection() != 20) return 0;
    return SPEC.isLoaded() ? RADIUS.get() : DEFAULT_RADIUS;
  }

  public static VerticalWindow sodium(Level level, int horizontal) {
    int r = radius(level);
    if (r == 0) return null;
    var sodium = ModList.get().getModContainerById("sodium");
    if (sodium.isPresent()
        && !sodium.get().getModInfo().getVersion().toString().split("\\+")[0].equals("0.8.15"))
      return null;
    int budget = SPEC.isLoaded() ? BUDGET.get() : DEFAULT_BUDGET;
    int effective = Math.min(r, horizontal);
    LogUtils.getLogger()
        .info(
            "Long Descent Sodium vertical range {} sections each way, budget {}",
            effective,
            budget);
    int shaft = Math.min(SPEC.isLoaded() ? SHAFT.get() : DEFAULT_SHAFT, horizontal - effective);
    return new VerticalWindow(
        level.getMinSection(), level.getMaxSection(), effective, budget, shaft);
  }

  private static int direction;
  private static long until = System.nanoTime();

  static void riding(double velocity) {
    if (Math.abs(velocity) < .015) return;
    direction = velocity > 0 ? 1 : -1;
    until = System.nanoTime() + 350_000_000L;
  }

  public static int motion() {
    return until - System.nanoTime() > 0 ? direction : 0;
  }

  private VerticalRender() {}
}
