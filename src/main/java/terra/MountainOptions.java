package terra;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** World-local Ascension controls. The enclosing field is absent on pre-5.0.2 worlds. */
public record MountainOptions(
    int peak,
    int frequency,
    int ruggedness,
    int snow,
    boolean caves,
    boolean waterfalls,
    boolean alpine,
    boolean living,
    boolean highlands,
    boolean erosion,
    boolean riverBanks,
    boolean naturalValleys,
    Landforms untamed,
    MountainStyle style) {
  public MountainOptions(
      int peak, int frequency, int ruggedness, int snow, boolean caves, boolean waterfalls,
      boolean alpine, boolean living, boolean highlands, boolean erosion, boolean riverBanks,
      boolean naturalValleys, Landforms untamed) {
    this(peak, frequency, ruggedness, snow, caves, waterfalls, alpine, living, highlands,
        erosion, riverBanks, naturalValleys, untamed, MountainStyle.ROLLING);
  }

  public MountainOptions withStyle(MountainStyle value) {
    return new MountainOptions(peak, frequency, ruggedness, snow, caves, waterfalls, alpine, living,
        highlands, erosion, riverBanks, naturalValleys, untamed, value);
  }

  public MountainOptions(
      int peak,
      int frequency,
      int ruggedness,
      int snow,
      boolean caves,
      boolean waterfalls,
      boolean alpine,
      boolean living,
      boolean highlands,
      boolean erosion,
      boolean riverBanks,
      boolean naturalValleys) {
    this(
        peak,
        frequency,
        ruggedness,
        snow,
        caves,
        waterfalls,
        alpine,
        living,
        highlands,
        erosion,
        riverBanks,
        naturalValleys,
        Landforms.OFF);
  }

  // Keep the pre-valley constructor for callers using the 5.0.9 profile.
  public MountainOptions(
      int peak,
      int frequency,
      int ruggedness,
      int snow,
      boolean caves,
      boolean waterfalls,
      boolean alpine,
      boolean living,
      boolean highlands,
      boolean erosion,
      boolean riverBanks) {
    this(
        peak,
        frequency,
        ruggedness,
        snow,
        caves,
        waterfalls,
        alpine,
        living,
        highlands,
        erosion,
        riverBanks,
        false);
  }

  public MountainOptions(
      int peak,
      int frequency,
      int ruggedness,
      int snow,
      boolean caves,
      boolean waterfalls,
      boolean alpine) {
    this(peak, frequency, ruggedness, snow, caves, waterfalls, alpine, false, false, false, false);
  }

  public MountainOptions(
      int peak, int frequency, int ruggedness, int snow, boolean caves, boolean waterfalls) {
    this(peak, frequency, ruggedness, snow, caves, waterfalls, Landforms.DEFAULT);
  }

  public MountainOptions(
      int peak,
      int frequency,
      int ruggedness,
      int snow,
      boolean caves,
      boolean waterfalls,
      Landforms forms) {
    this(
        peak,
        frequency,
        ruggedness,
        snow,
        caves,
        waterfalls,
        true,
        true,
        true,
        true,
        true,
        true,
        forms);
  }

  // Only new worlds and the Reset button use Classic Peaks. Omitted style in saves means Rolling.
  public static final MountainOptions DEFAULT =
      new MountainOptions(500, 100, 100, 300, true, true, Landforms.OFF).withStyle(MountainStyle.CLASSIC);
  public static final Codec<MountainOptions> CODEC =
      RecordCodecBuilder.create(
          i ->
              i.group(
                      Codec.intRange(256, 500)
                          .optionalFieldOf("peak", 500)
                          .forGetter(MountainOptions::peak),
                      Codec.intRange(25, 175)
                          .optionalFieldOf("frequency", 100)
                          .forGetter(MountainOptions::frequency),
                      Codec.intRange(0, 200)
                          .optionalFieldOf("ruggedness", 100)
                          .forGetter(MountainOptions::ruggedness),
                      Codec.intRange(160, 500)
                          .optionalFieldOf("snow_line", 300)
                          .forGetter(MountainOptions::snow),
                      Codec.BOOL
                          .optionalFieldOf("mountain_caves", true)
                          .forGetter(MountainOptions::caves),
                      Codec.BOOL
                          .optionalFieldOf("waterfalls", true)
                          .forGetter(MountainOptions::waterfalls),
                      Codec.BOOL
                          .optionalFieldOf("alpine", false)
                          .forGetter(MountainOptions::alpine),
                      Codec.BOOL
                          .optionalFieldOf("living", false)
                          .forGetter(MountainOptions::living),
                      Codec.BOOL
                          .optionalFieldOf("highlands", false)
                          .forGetter(MountainOptions::highlands),
                      Codec.BOOL
                          .optionalFieldOf("erosion", false)
                          .forGetter(MountainOptions::erosion),
                      Codec.BOOL
                          .optionalFieldOf("river_banks", false)
                          .forGetter(MountainOptions::riverBanks),
                      Codec.BOOL
                          .optionalFieldOf("natural_valleys", false)
                          .forGetter(MountainOptions::naturalValleys),
                      Landforms.CODEC
                          .optionalFieldOf("untamed", Landforms.OFF)
                          .forGetter(MountainOptions::untamed),
                      MountainStyle.CODEC.optionalFieldOf("style", MountainStyle.ROLLING)
                          .forGetter(MountainOptions::style))
                  .apply(i, MountainOptions::new));

  public MountainOptions {
    java.util.Objects.requireNonNull(style);
    if (peak < 256
        || peak > 500
        || frequency < 25
        || frequency > 175
        || ruggedness < 0
        || ruggedness > 200
        || snow < 160
        || snow > 500)
      throw new IllegalArgumentException("Mountain settings outside supported range");
  }
}
