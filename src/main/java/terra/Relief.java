package terra;

import terra.internal.terracore.Curves;
import static terra.Geology.Field.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Underground geology. */
public final class Relief {
  private Relief() {}

  public enum Region {
    LIMESTONE,
    GRANITE,
    VOLCANIC,
    SEDIMENTARY,
    CRYSTALLINE,
    FAULT,
    ABYSSAL
  }

  static double noise(long s, int x, int z, int scale) {
    return HadalOcean.noise(s, x, z, scale);
  }

  static double smooth(double t) {
    return Curves.smooth(t);
  }

  static double faultLine(long seed, int x, int z) {
    return noise(seed + 19, x, z, 317) + .14 * noise(seed + 20, x, z, 64);
  }

  public static double fault(long seed, int x, int z, Geology g) {
    if (g.get(FAULTS) == 0) return 0;
    double line = faultLine(seed, x, z);
    return smooth(1 - Math.abs(line) / (.048 * g.scale(FAULTS)));
  }

  public static Region region(long seed, int x, int z, Geology g) {
    if (fault(seed, x, z, g) > .6) return Region.FAULT;
    double n = noise(seed + 914, x, z, 390) * Math.max(.3, g.scale(REGIONS));
    if (n < -.48) return Region.ABYSSAL;
    if (n < -.25) return Region.GRANITE;
    if (n < -.08) return Region.CRYSTALLINE;
    if (n < .14) return Region.SEDIMENTARY;
    if (n < .39) return Region.LIMESTONE;
    return Region.VOLCANIC;
  }

  static double chimney(long seed, int x, int z, Geology g) {
    if (g.get(VOLCANISM) == 0) return 0;
    int a = x >> 9, b = z >> 9;
    long h = Terrain.hash(seed, a, 1043, b);
    if ((h >>> 40 & 255) >= 55 * g.scale(VOLCANISM)) return 0;
    double r = Math.hypot((x & 511) - 192 - (h & 127), (z & 511) - 192 - (h >>> 8 & 127));
    return Math.max(0, 1 - r / 116.);
  }
}
