import descent.HadalOcean;
import descent.Strata;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Climate;

/** Run on the server thread in a new Large Oceans world. Repeat on different seeds. */
public final class ShelfRegression {
  public static void check(ServerLevel l) throws Exception {
    var state = l.getChunkSource().randomState().sampler();
    var src = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    if (!src.smoothShelves || !src.blended) throw new AssertionError("new preset flag missing");
    var shape =
        HadalOcean.class.getDeclaredMethod(
            "shape", Climate.Sampler.class, int.class, int.class, Strata.class);
    shape.setAccessible(true);
    int count = 0, changed = 0, edge = 0, flat = 0;
    long before = 0, after = 0;
    int plain = HadalOcean.basinFloor(src);
    for (int q = -6; q <= 6; q++)
      for (int r = -6; r <= 6; r++) {
        int x0 = q * 384, z0 = r * 384;
        int[] raw = new int[289], adjusted = new int[289];
        for (int i = 0; i < 289; i++) {
          int x = x0 + i % 17 * 4, z = z0 + i / 17 * 4;
          int a = raw[i] = (int) shape.invoke(null, state, x, z, src);
          int b = adjusted[i] = HadalOcean.seabed(state, x, z, src);
          if (a >= 0 || a <= plain) {
            if (a != b) throw new AssertionError("shore or deep floor changed");
            if (a <= plain) flat++;
          } else if (b >= 0 || b < plain) throw new AssertionError("slope out of bounds");
          if (a != b) changed++;
          count++;
        }
        // Force overlapping cache slots. Revisit in reverse including negative chunk edges.
        for (int i = 288; i >= 0; i--) {
          int x = x0 + i % 17 * 4, z = z0 + i / 17 * 4;
          var fields = descenthorizons.Fields.forSampler(state);
          fields.forSource(src).put(x + 16384, z, 63);
          fields.rawBed.put(x + 16384, z, 63);
          if (adjusted[i] != HadalOcean.seabed(state, x, z, src))
            throw new AssertionError("order dependence");
          if (i % 17 == 0 || i % 17 == 16 || i < 17 || i >= 272) continue;
          for (int step : new int[] {1, 17}) {
            if (raw[i] < 0 && raw[i] > plain) {
              before += Math.abs(raw[i - step] + raw[i + step] - 2 * raw[i]);
              after += Math.abs(adjusted[i - step] + adjusted[i + step] - 2 * adjusted[i]);
            }
            if ((step == 1 ? x : z) % 16 != 0) continue;
            int a = adjusted[i - step], b = adjusted[i];
            int last =
                HadalOcean.seabed(state, x - (step == 1 ? 1 : 0), z - (step == 17 ? 1 : 0), src);
            if (last != Math.floorDiv(a + 3 * b + 2, 4))
              throw new AssertionError("seam " + x + " " + z);
            edge++;
          }
        }
      }
    System.out.println(
        "PROBE seed "
            + l.getSeed()
            + " nodes "
            + count
            + " adjusted "
            + changed
            + " deep "
            + flat
            + " border checks "
            + edge
            + " total shelf curvature "
            + before
            + " -> "
            + after);
    if (changed == 0 || flat == 0 || after >= before) throw new AssertionError("no smoothing");
  }
}
