package terra;

import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class MountainFoundation {
  public static void verify() {
    var box = new BoundingBox(-5, 220, 6, 9, 236, 18);
    if (!FoundationSurvey.fitsMountain(box, 220, (x, z) -> 220 + (z - 6) / 7)
        || FoundationSurvey.fitsMountain(box, 220, (x, z) -> x == 1 && z == 10 ? 218 : 220)
        || FoundationSurvey.fitsMountain(box, 220, (x, z) -> z == 20 ? 140 : 220)
        || FoundationSurvey.fitsMountain(box, 220, (x, z) -> 226)
        || FoundationSurvey.fitsMountain(
            new BoundingBox(0, 0, 0, 128, 8, 10), 220, (x, z) -> 220))
      throw new AssertionError("Unexpected mountain foundation approval");
  }
}
