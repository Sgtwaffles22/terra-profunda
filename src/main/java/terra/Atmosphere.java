package terra;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Percentages. Zero disables a layer independently of the others. */
public record Atmosphere(int shelter, int ambience, int snow, int whiteout) {
  public static final Atmosphere DEFAULT = new Atmosphere(25, 65, 75, 65);
  private static ModConfigSpec.IntValue indoors, calls, flakes, visibility;

  public Atmosphere {
    if (shelter < 0
        || shelter > 100
        || ambience < 0
        || ambience > 100
        || snow < 0
        || snow > 100
        || whiteout < 0
        || whiteout > 100) throw new IllegalArgumentException("Invalid atmosphere percentage");
  }

  static void configure(ModConfigSpec.Builder b) {
    b.push("mountainWeather");
    indoors =
        b.comment("Wind heard under cover as a percentage of outdoor wind.")
            .defineInRange("shelter", DEFAULT.shelter, 0, 100);
    calls =
        b.comment("Distant rock and glacier sound volume.")
            .defineInRange("ambience", DEFAULT.ambience, 0, 100);
    flakes =
        b.comment("Local blowing snow particle density.")
            .defineInRange("snow", DEFAULT.snow, 0, 100);
    visibility =
        b.comment("Whiteout intensity during severe alpine storms.")
            .defineInRange("whiteout", DEFAULT.whiteout, 0, 100);
    b.pop();
  }

  public static Atmosphere current() {
    return VerticalRender.loaded()
        ? new Atmosphere(indoors.get(), calls.get(), flakes.get(), visibility.get())
        : DEFAULT;
  }

  void apply() {
    indoors.set(shelter);
    calls.set(ambience);
    flakes.set(snow);
    visibility.set(whiteout);
  }
}
