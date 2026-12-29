package descent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client preferences only. Never persist changes in Distant Horizons' own config. */
public record HorizonOptions(
    boolean enabled,
    int profile,
    boolean caves,
    boolean ocean,
    boolean textures,
    boolean throttle,
    boolean overlay,
    int target,
    int detail,
    int work,
    boolean oceanFloorLimit) {
  public static final HorizonOptions DEFAULT =
      new HorizonOptions(false, 1, true, false, true, true, false, 60, 25, 2);

  public HorizonOptions(
      boolean enabled, int profile, boolean caves, boolean ocean, boolean textures,
      boolean throttle, boolean overlay, int target, int detail, int work) {
    this(enabled, profile, caves, ocean, textures, throttle, overlay, target, detail, work, true);
  }

  public HorizonOptions {
    if (profile < 0
        || profile > 3
        || target < 30
        || target > 240
        || detail < 0
        || detail > 100
        || work < 0
        || work > 4) throw new IllegalArgumentException();
  }

  private static ModConfigSpec.IntValue quality, fps, percent, budget;
  private static ModConfigSpec.BooleanValue master, underground, water, simple, adaptive, stats, floorLimit;

  static void configure(ModConfigSpec.Builder b) {
    b.push("distantHorizons");
    master = b.define("enabled", false);
    quality =
        b.comment("0 Maximum FPS, 1 Balanced, 2 Quality, 3 Cinematic")
            .defineInRange("profile", 1, 0, 3);
    underground = b.define("caveCulling", true);
    water = b.define("oceanCulling", false);
    floorLimit =
        b.comment(
                "Hide distant ocean detail below Y 0 when viewed from above. Diving restores full"
                    + " depth. Works independently of view overrides.")
            .define("oceanFloorLimit", DEFAULT.oceanFloorLimit());
    simple = b.define("simplifyTextures", true);
    budget =
        b.comment(
                "Temporary DH CPU profile in local deep worlds. 0 DH, 1 Economy, 2 Balanced, 3"
                    + " Performance, 4 Maximum.")
            .defineInRange("generationBudget", 2, 0, 4);
    adaptive = b.define("adaptiveGeneration", true);
    stats = b.define("overlay", false);
    fps = b.defineInRange("targetFps", 60, 30, 240);
    percent =
        b.comment("Percent of DH radius eligible for the second pass. Zero requests surface only.")
            .defineInRange("generationDetailPercent", 25, 0, 100);
    b.pop();
  }

  public static HorizonOptions current() {
    return VerticalRender.loaded()
        ? new HorizonOptions(
            master.get(),
            quality.get(),
            underground.get(),
            water.get(),
            simple.get(),
            adaptive.get(),
            stats.get(),
            fps.get(),
            percent.get(),
            budget.get(),
            floorLimit.get())
        : DEFAULT;
  }

  public void save() {
    if (!VerticalRender.loaded() || equals(current())) return;
    master.set(enabled);
    quality.set(profile);
    underground.set(caves);
    water.set(ocean);
    floorLimit.set(oceanFloorLimit);
    simple.set(textures);
    adaptive.set(throttle);
    stats.set(overlay);
    fps.set(target);
    percent.set(detail);
    budget.set(work);
    VerticalRender.savePreferences();
  }
}
