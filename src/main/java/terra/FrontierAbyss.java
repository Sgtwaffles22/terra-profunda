package terra;

import static terra.Relief.*;
import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.world.level.block.Block;

/** Split the trench at a fault and grade only the faces between the two level beds. */
final class FrontierAbyss {
  private FrontierAbyss() {}

  static double trench(long seed, int x, int z, double distance, double fault, double width) {
    double q = fault / width;
    if (q >= .32) return 0;
    double split = smooth((noise(seed + 71, x, z, 244) + .25) * 1.8);
    double branch = Math.abs(q - .235 * split);
    double wall = Math.max(smooth((.16 - q) / .11), smooth((.08 - branch) / .059) * split);
    double terrace = .4 * smooth(wall / .41) + .6 * smooth((wall - .51) / .49);
    return smooth((distance - 448) / 80.) * (.28 * wall + .72 * terrace);
  }

  static double escarpment(double slope, double ridge, double detail) {
    double gorge = smooth(1 - Math.abs(ridge + .17 * detail) / .16);
    double ramp = slope + .6 * slope * (1 - slope) * gorge;
    return .65 * smooth(ramp) + .17 * smooth(ramp / .41) + .18 * smooth((ramp - .57) / .43);
  }

  static Block stratum(int x, int y, int z) {
    int band = Math.floorMod(y + (x >> 4) - (z >> 5), 48);
    if (band < 6) return TUFF;
    if (band > 37) return SMOOTH_BASALT;
    return band > 31 ? BLACKSTONE : DEEPSLATE;
  }
}
