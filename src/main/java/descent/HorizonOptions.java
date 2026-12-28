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
    int detail) {
  public static final HorizonOptions DEFAULT =
      new HorizonOptions(true, 1, true, true, true, true, false, 60, 25);

  public HorizonOptions {
    if (profile < 0 || profile > 3 || target < 30 || target > 240 || detail < 0 || detail > 100)
      throw new IllegalArgumentException();
  }

  private static ModConfigSpec.IntValue quality, fps, percent;
  private static ModConfigSpec.BooleanValue master, underground, water, simple, adaptive, stats;

  static void configure(ModConfigSpec.Builder b) {
    b.push("distantHorizons");
    master = b.define("enabled", true);
    quality =
        b.comment("0 Maximum FPS, 1 Balanced, 2 Quality, 3 Cinematic")
            .defineInRange("profile", 1, 0, 3);
    underground = b.define("caveCulling", true);
    water = b.define("oceanCulling", true);
    simple = b.define("simplifyTextures", true);
    adaptive = b.define("adaptiveWork", true);
    stats = b.define("overlay", false);
    fps = b.defineInRange("targetFps", 60, 30, 240);
    percent =
        b.comment("Percent of DH radius eligible for the second pass. Zero requests surface only.")
            .defineInRange("detailPercent", 25, 0, 100);
    b.pop();
  }

  public static HorizonOptions current() {
    return ClientPreferences.loaded()
        ? new HorizonOptions(
            master.get(),
            quality.get(),
            underground.get(),
            water.get(),
            simple.get(),
            adaptive.get(),
            stats.get(),
            fps.get(),
            percent.get())
        : DEFAULT;
  }

  public void save() {
    if (!ClientPreferences.loaded() || equals(current())) return;
    master.set(enabled);
    quality.set(profile);
    underground.set(caves);
    water.set(ocean);
    simple.set(textures);
    adaptive.set(throttle);
    stats.set(overlay);
    fps.set(target);
    percent.set(detail);
    ClientPreferences.savePreferences();
  }
}
