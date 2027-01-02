package terra;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Saved per Ascension world. The same style drives the atlas, playable chunks and DH. */
public enum MountainStyle implements StringRepresentable {
  ROLLING("rolling", .0),
  BALANCED("balanced", .45),
  ALPINE("alpine", 1.0),
  GRAND("grand", .6),
  CLASSIC("classic", .10);

  public static final Codec<MountainStyle> CODEC = StringRepresentable.fromEnum(MountainStyle::values);
  private final String id;
  final double relief;

  MountainStyle(String id, double relief) {
    this.id = id;
    this.relief = relief;
  }

  @Override
  public String getSerializedName() {
    return id;
  }
}
