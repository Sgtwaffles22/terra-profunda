package terra;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** New worlds opt in with an empty map. Absent maps keep the original terrain. */
public record Landforms(int volcanoes, int glaciers, int coasts, int habitats) {
  public static final Landforms OFF = new Landforms(0, 0, 0, 0);
  public static final Landforms DEFAULT = new Landforms(35, 55, 65, 80);
  private static final Codec<Integer> RATE = Codec.intRange(0, 100);
  public static final Codec<Landforms> CODEC =
      RecordCodecBuilder.create(
          i ->
              i.group(
                      RATE.optionalFieldOf("volcanoes", DEFAULT.volcanoes)
                          .forGetter(Landforms::volcanoes),
                      RATE.optionalFieldOf("glaciers", DEFAULT.glaciers)
                          .forGetter(Landforms::glaciers),
                      RATE.optionalFieldOf("coasts", DEFAULT.coasts).forGetter(Landforms::coasts),
                      RATE.optionalFieldOf("habitats", DEFAULT.habitats)
                          .forGetter(Landforms::habitats))
                  .apply(i, Landforms::new));

  public Landforms {
    if (volcanoes < 0
        || volcanoes > 100
        || glaciers < 0
        || glaciers > 100
        || coasts < 0
        || coasts > 100
        || habitats < 0
        || habitats > 100) throw new IllegalArgumentException("Frequency outside 0 to 100");
  }
}
