package testmod;

import static testmod.Probe.require;

import java.lang.reflect.Method;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;

/** Compare per-column results to the uncached formulas, including negative bands and aliases. */
final class RegionColumnProbe {
  static Method method(Class<?> type, String name, Class<?>... args) throws Exception {
    Method m = type.getDeclaredMethod(name, args);
    m.setAccessible(true);
    return m;
  }

  static void run() throws Exception {
    Class<?> type = Class.forName("descent.BiomeRegions");
    var at = method(type, "at", long.class);
    var heat = method(type, "heat", int.class, int.class, int.class);
    var shift = method(type, "shift", int.class, int.class);
    var noise = method(descent.Relief.class, "noise", long.class, int.class, int.class, int.class);
    int count = 0;
    for (long salt : new long[] {42, -1479, Long.MAX_VALUE, 0, 42}) {
      var regions = at.invoke(null, salt);
      var rng = new XoroshiroRandomSource(salt ^ 0x41b59d24L);
      new ImprovedNoise(rng);
      new ImprovedNoise(rng);
      var relief = new ImprovedNoise(rng);
      for (int offset : new int[] {0, -4, 0, 7000000, -7000000, -1, 3}) {
        for (int y = -508; y <= 8; y += 1)
          for (int cell = 0; cell < 16; cell++) {
            int x = offset + (cell & 3), z = (cell >> 2) - offset;
            int k = Math.floorDiv(y, 48);
            double t = Math.floorMod(y, 48) / 48.;
            t = t * t * (3 - 2 * t);
            double a = (double) noise.invoke(null, salt + 871L + k * 0x9E3779B97F4A7C15L, x, z, 96);
            double b =
                (double) noise.invoke(null, salt + 871L + (k + 1) * 0x9E3779B97F4A7C15L, x, z, 96);
            int expected =
                (int)
                    Math.round(
                        18 * relief.noise(x / 60., 0, z / 60.)
                            + 5 * relief.noise(x / 21., 19, z / 21.));
            require((int) shift.invoke(regions, x, z) == expected, "offset changed");
            double actual = (double) heat.invoke(regions, x, y, z);
            require(
                Double.doubleToLongBits(actual) == Double.doubleToLongBits(a + (b - a) * t),
                "temperature changed");
            count++;
          }
      }
    }
    System.out.println("PROBE exact cave noise and shift samples " + count);
  }
}
