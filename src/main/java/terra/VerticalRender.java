package terra;

import com.mojang.logging.LogUtils;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Read once per renderer construction. Never change the level's real height or chunk tickets. */
public final class VerticalRender {
  public static final int MAX_RADIUS = 32, MAX_SHAFT = 16;
  public static final Range DEFAULTS = new Range(0, 2);

  public record Range(int sections, int shaft, boolean adaptive) {
    public Range(int sections, int shaft) {
      this(sections, shaft, true);
    }

    public Range {
      if (sections < 0 || sections > MAX_RADIUS || shaft < 0 || shaft > MAX_SHAFT)
        throw new IllegalArgumentException("Vertical distance outside config range");
    }

    public boolean fullDepth() {
      return sections > 0 && shaft == MAX_SHAFT;
    }

    public int above(int horizontal) {
      return sections == 0 ? horizontal : Math.min(horizontal, sections);
    }

    public int below(int horizontal, boolean sodium) {
      return sodium && sections > 0 ? Math.min(horizontal, sections + shaft) : above(horizontal);
    }
  }

  private static final int DEFAULT_BUDGET = 256;
  private static final ModConfigSpec SPEC;
  private static final ModConfigSpec.BooleanValue ADAPTIVE, DIVE_FADE, DEEP_CALLS;
  private static final ModConfigSpec.IntValue RADIUS,
      BUDGET,
      SHAFT,
      WATER_DEPTH,
      DARKNESS,
      WIND_HEIGHT,
      WIND_VOLUME;

  static {
    var builder = new ModConfigSpec.Builder();
    RADIUS =
        builder
            .comment(
                "Terrain sections above and below the camera in a Terra Profunda Overworld.",
                "Each section is 16 blocks. Zero restores the normal renderer. Restart after"
                    + " editing.")
            .defineInRange("verticalSections", DEFAULTS.sections(), 0, MAX_RADIUS);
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
                "16 renders to the floor in all loaded columns. Zero disables extra depth. Restart"
                    + " after editing.")
            .defineInRange("shaftSections", DEFAULTS.shaft(), 0, MAX_SHAFT);
    ADAPTIVE =
        builder
            .comment(
                "In Full depth, simplify distant pit floors and walls while keeping nearby terrain"
                    + " detailed.")
            .define("adaptiveDepth", true);
    WATER_DEPTH =
        builder
            .comment("Opaque ocean backdrop depth in blocks. Tint begins halfway down.")
            .defineInRange("oceanVisibility", 96, 48, 160);
    DARKNESS =
        builder
            .comment("Ocean tint strength in percent. The sky blocker remains opaque.")
            .defineInRange("oceanDarkness", 100, 25, 150);
    DIVE_FADE =
        builder
            .comment("Fade unlit water and fog with depth in Hadal oceans.")
            .define("oceanDiveFade", true);
    DEEP_CALLS =
        builder
            .comment("Occasional distant calls during deep ocean dives. Uses Ambient volume.")
            .define("deepOceanCalls", true);
    builder.push("wind");
    WIND_HEIGHT =
        builder
            .comment("Camera height where exposed Ascension wind starts fading in.")
            .defineInRange("startY", Wind.DEFAULT.startY(), Wind.MIN, Wind.MAX);
    WIND_VOLUME =
        builder
            .comment("Percent of alpine wind volume. Zero mutes both breeze and gusts.")
            .defineInRange("volume", Wind.DEFAULT.volume(), 0, 100);
    builder.pop();
    Atmosphere.configure(builder);
    FogOptions.configure(builder);
    HorizonOptions.configure(builder);
    SPEC = builder.build();
  }

  static void register(ModContainer container) {
    container.registerConfig(ModConfig.Type.CLIENT, SPEC, "terra-client.toml");
  }

  public static VerticalWindow.Ocean ocean;

  public interface View {
    int terra$verticalDistance();
  }

  public static boolean loaded() {
    return SPEC.isLoaded();
  }

  static void savePreferences() {
    SPEC.save();
  }

  public static Range current() {
    return loaded() ? new Range(RADIUS.get(), SHAFT.get(), ADAPTIVE.get()) : DEFAULTS;
  }

  public static OceanMask.Visibility visibility() {
    return loaded()
        ? new OceanMask.Visibility(WATER_DEPTH.get(), DARKNESS.get())
        : OceanMask.Visibility.DEFAULT;
  }

  public record Dive(boolean fade, boolean calls) {
    public static final Dive DEFAULT = new Dive(true, true);
  }

  public static Dive dive() {
    return loaded() ? new Dive(DIVE_FADE.get(), DEEP_CALLS.get()) : Dive.DEFAULT;
  }

  public record Wind(int startY, int volume) {
    public static final int MIN = 144, MAX = 512;
    public static final Wind DEFAULT = new Wind(200, 100);

    public Wind {
      if (startY < MIN || startY > MAX || volume < 0 || volume > 100)
        throw new IllegalArgumentException("Wind outside config range");
    }
  }

  public static Wind wind() {
    return loaded() ? new Wind(WIND_HEIGHT.get(), WIND_VOLUME.get()) : Wind.DEFAULT;
  }

  public static boolean save(Range next) {
    return save(next, visibility());
  }

  public static boolean save(Range next, OceanMask.Visibility view) {
    return save(next, view, dive());
  }

  public static boolean save(Range next, OceanMask.Visibility view, Dive options) {
    return save(next, view, options, FogOptions.current());
  }

  public static boolean save(Range next, OceanMask.Visibility view, Dive options, FogOptions fog) {
    return save(next, view, options, fog, wind());
  }

  public static boolean save(
      Range next, OceanMask.Visibility view, Dive options, FogOptions fog, Wind wind) {
    return save(next, view, options, fog, wind, Atmosphere.current());
  }

  public static boolean save(
      Range next,
      OceanMask.Visibility view,
      Dive options,
      FogOptions fog,
      Wind wind,
      Atmosphere weather) {
    if (!loaded()
        || (next.equals(current())
            && view.equals(visibility())
            && options.equals(dive())
            && wind.equals(wind())
            && weather.equals(Atmosphere.current())
            && fog.equals(FogOptions.current()))) return false;
    fog.apply();
    weather.apply();
    WIND_HEIGHT.set(wind.startY());
    WIND_VOLUME.set(wind.volume());
    DIVE_FADE.set(options.fade());
    DEEP_CALLS.set(options.calls());
    WATER_DEPTH.set(view.depth());
    DARKNESS.set(view.darkness());

    RADIUS.set(next.sections());
    SHAFT.set(next.shaft());
    ADAPTIVE.set(next.adaptive());
    SPEC.save();
    return true;
  }

  public static boolean applies(Level level) {
    return level != null
        && level.dimension() == Level.OVERWORLD
        && Depth.matches(level)
        && Depth.supported(level.getMinBuildHeight())
        && (level.getMaxSection() == 20
            || (Depth.ascension(level)
                && level.getMaxSection() == (Depth.compact(level) ? 48 : 127)));
  }

  public static int radius(Level level) {
    return applies(level) ? current().sections() : 0;
  }

  private static boolean supportedVersion(String version) {
    return version.split("\\+")[0].equals("0.8.15");
  }

  public static boolean shaftAvailable() {
    return ModList.get()
        .getModContainerById("sodium")
        .map(mod -> supportedVersion(mod.getModInfo().getVersion().toString()))
        .orElse(false);
  }

  public static VerticalWindow sodium(Level level, int horizontal) {
    if (!applies(level)) return null;
    var range = current();
    if (range.sections() == 0) return null;
    var sodium = ModList.get().getModContainerById("sodium");
    if (sodium.isPresent() && !supportedVersion(sodium.get().getModInfo().getVersion().toString()))
      return null;
    int budget = SPEC.isLoaded() ? BUDGET.get() : DEFAULT_BUDGET;
    var result = window(level, horizontal, range, budget);
    result.undergroundRange(horizontal);
    if (ocean != null && Depth.hadal(level)) result.ocean(ocean);
    return result;
  }

  private static VerticalWindow window(Level level, int horizontal, Range range, int budget) {
    int effective = range.above(horizontal);
    LogUtils.getLogger()
        .info(
            "Terra Profunda Sodium vertical range {} sections each way, budget {}",
            effective,
            budget);
    int shaft = range.below(horizontal, true) - effective;
    if (range.fullDepth())
      LogUtils.getLogger()
          .info(
              "Terra Profunda full depth down to Y {}, adaptive {}",
              level.getMinBuildHeight(),
              range.adaptive());
    return new VerticalWindow(
        level.getMinSection(),
        level.getMaxSection(),
        effective,
        budget,
        shaft,
        range.fullDepth(),
        range.adaptive());
  }

  private static int direction;
  private static long until = System.nanoTime();

  public static void riding(double velocity) {
    if (Math.abs(velocity) < .015) return;
    direction = velocity > 0 ? 1 : -1;
    until = System.nanoTime() + 350_000_000L;
  }

  public static int motion() {
    return until - System.nanoTime() > 0 ? direction : 0;
  }

  private VerticalRender() {}
}
