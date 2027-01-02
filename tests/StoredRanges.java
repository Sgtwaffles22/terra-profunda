package testmod;

import com.mojang.serialization.JsonOps;
import net.minecraft.server.level.ServerLevel;
import terra.*;

/** Compare pre-existing styles on the same seed using the same test class in both builds. */
public final class StoredRanges {
  public static void verify(ServerLevel level) {
    var sampler = level.getChunkSource().randomState().sampler();
    var old = new MountainOptions(500, 100, 100, 300, true, true, Landforms.DEFAULT).withStyle(MountainStyle.ROLLING);
    var codec = MountainOptions.CODEC;
    var json = codec.encodeStart(JsonOps.INSTANCE, old).getOrThrow().getAsJsonObject();
    json.remove("style");
    if (!codec.parse(JsonOps.INSTANCE, json).getOrThrow().equals(old))
      throw new AssertionError("Old world changed its style");
    for (int generation : new int[] {9, 10, 11, 12}) {
      for (var style : MountainStyle.values()) {
        if (generation < 12 && style == MountainStyle.CLASSIC) continue;
        var model = new Ascension((generation == 12 ? MountainOptions.DEFAULT : old).withStyle(style), generation);
        long fingerprint = 1;
        for (int dz = -192; dz < 192; dz += 4)
          for (int dx = -192; dx < 192; dx += 4) {
            var p = model.profile(sampler, 5280 + dx, 11360 + dz);
            fingerprint = 31 * fingerprint + p.hashCode();
          }
        System.out.printf("PROBE stored %d %s %016x%n", generation, style, fingerprint);
      }
    }
  }
}
