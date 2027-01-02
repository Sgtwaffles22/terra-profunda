package testmod;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import terra.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Run on a disposable default Ascension server with seed 0 after registry setup. */
public final class WildHighlandsProbe {
  public static void verify(ServerLevel level) {
    var state = level.getChunkSource().randomState();
    var climate = state.sampler();
    var model = ((Strata) level.getChunkSource().getGenerator().getBiomeSource()).mountains;
    var old =
        MountainOptions.CODEC
            .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"living\":true,\"alpine\":true}"))
            .getOrThrow();
    if (old.highlands() || !old.living()) throw new AssertionError("5.0.6 options");
    var archived = new Ascension(old);
    var saved =
        MountainOptions.CODEC
            .parse(
                JsonOps.INSTANCE,
                JsonParser.parseString(
                    "{\"living\":true,\"highlands\":true,\"erosion\":true,\"alpine\":true}"))
            .getOrThrow();
    if (saved.riverBanks() || !model.riverBanks) throw new AssertionError("saved river rules");
    var erosionModel = new Ascension(saved);
    if (archived.surface(climate, -4080, 10224) != 288
        || erosionModel.surface(climate, -4080, 10224) != 314
        || model.surface(climate, -4128, 10128) != 314) throw new AssertionError("hanging basin");
    var previous =
        MountainOptions.CODEC
            .parse(
                JsonOps.INSTANCE,
                JsonParser.parseString("{\"living\":true,\"alpine\":true,\"highlands\":true}"))
            .getOrThrow();
    var original = new Ascension(previous);
    if (!previous.highlands()
        || previous.erosion()
        || original.surface(climate, -4080, 10224) != 314)
      throw new AssertionError("5.0.7 options");
    long before = 0, after = 0, samples = 0, steepBefore = 0, steepAfter = 0;
    for (int x = -11000; x < -7500; x += 10)
      for (int z = -500; z < 2400; z += 10) {
        var a = original.profile(climate, x, z);
        var b = erosionModel.profile(climate, x, z);
        if (a.bed() < 90
            || a.bed() > 230
            || b.bed() < 90
            || b.bed() > 230
            || a.bank()
            || b.bank()
            || a.surface() != a.bed()
            || b.surface() != b.bed()) continue;
        for (int dx = 0; dx < 2; dx++) {
          int da = Math.abs(a.bed() - original.surface(climate, x + dx, z + 1 - dx));
          int db = Math.abs(b.bed() - erosionModel.surface(climate, x + dx, z + 1 - dx));
          before += da;
          after += db;
          samples++;
          if (da >= 4) steepBefore++;
          if (db >= 4) steepAfter++;
        }
      }
    System.out.println(
        "PROBE foothill edges="
            + samples
            + " total step="
            + before
            + " -> "
            + after
            + " four-block steps="
            + steepBefore
            + " -> "
            + steepAfter);
    if (samples < 1000 || after >= before || steepAfter >= steepBefore)
      throw new AssertionError("foothill erosion");
    var lake = model.profile(climate, -4128, 10128);
    if (!level.getBlockState(new BlockPos(-4128, lake.bed(), 10128)).is(Blocks.PACKED_ICE))
      throw new AssertionError("glacial lake");
    int bridges = 0, gravel = 0;
    for (int x = -11000; x < -7500; x += 3)
      for (int z = -500; z < 2400; z += 3) {
        var q = model.profile(climate, x, z);
        if (q.scree() && gravel == 0 && q.bed() > 210) {
          var top = new BlockPos(x, q.bed(), z);
          if (level.getBlockState(top).is(Blocks.GRAVEL)) {
            if (!level.getBlockState(top.below()).blocksMotion())
              throw new AssertionError("loose gravel");
            gravel++;
          }
        }
        if (q.archRoof() == 0) continue;
        int y = q.archRoof();
        for (int k = 0; k < 2; k++) {
          int dx = k, dz = 1 - k;
          if (model.surface(climate, x + 11 * dx, z + 11 * dz) >= q.archFloor()
              || model.surface(climate, x - 11 * dx, z - 11 * dz) >= q.archFloor()) continue;
          // Require a continuous deck running between two banks, with an open ravine on either
          // side.
          boolean spanning = true;
          for (int sign : new int[] {1, -1}) {
            boolean landed = false;
            for (int r = 1; r <= 28; r++) {
              var other = model.profile(climate, x + sign * r * dz, z + sign * r * dx);
              if (other.bed() < y || other.archRoof() > y) break;
              if (other.archRoof() == 0) {
                landed = true;
                break;
              }
            }
            spanning &= landed;
          }
          if (!spanning) continue;
          if (bridges++ == 0) {
            var deck = new BlockPos(x, y, z);
            System.out.println("PROBE bridge " + deck);
            if (!level.getBlockState(deck).blocksMotion()
                || !level.getBlockState(deck.below()).isAir())
              throw new AssertionError("bridge differs in generated chunk");
          }
        }
      }
    System.out.println("PROBE spanning bridge samples=" + bridges + " gravel=" + gravel);
    if (bridges == 0 || gravel == 0) throw new AssertionError("missing highland forms");
  }
}
