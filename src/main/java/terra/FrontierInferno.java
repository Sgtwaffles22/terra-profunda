package terra;

import static terra.Geology.Field.*;
import static terra.NetherTerrain.SEA;
import static terra.Relief.*;
import static net.minecraft.world.level.block.Blocks.*;

import net.minecraft.world.level.block.Block;

/**
 * Fold lava channels through the integrated Nether's native density. Positive density is open
 * space. The entrance and lower boundary stay native.
 */
final class FrontierInferno {
  private FrontierInferno() {}

  static void shape(double[] grid, int index, int x, int z, long seed, int ceiling, Geology g) {
    double vaults = g.scale(VAULTS), seas = g.scale(LAVA_SEAS), volcanic = g.scale(VOLCANISM);
    if (vaults <= 0) return;
    double phase = (seed & 65535) * .000096;
    double turn = 32 * Math.sin(z * .012 + phase) + 21 * noise(seed + 401, x, z, 120);
    double cross = Math.floorMod(x + 192, 384) - 192 - turn;
    double width = 55 + 20 * noise(seed + 329, x, z, 88);
    double dist = Math.abs(cross);
    if (dist > width + 47) return;
    double rib = noise(seed + 211, x, z, 31);
    double altitude = ceiling - SEA - 38;
    double roof = altitude * (.59 + .13 * noise(seed + 123, x, z, 107) + .1 * rib);
    double bank = dist / width;
    double cut = (1 - bank) * Math.min(1.6, vaults);
    double base = 17 - 36 * seas + 35 * smooth(bank) + 6 * rib;
    double axis = Math.floorMod(z + 128, 256) - 128 + 9 * Math.sin(cross * .045 + phase);
    double deck = altitude * .32 - 13 * bank * bank;
    double causeway = (Math.abs(axis) - 9) / 6;
    double tower = Math.hypot(dist - .59 * width, axis);
    double lip = smooth((width + 47 - dist) / 24);
    for (int y = SEA - 28; y <= ceiling - 28; y += 4) {
      int k = index + ((y + 2000) >> 2) * 25;
      double h = y - SEA;
      double gate =
          lip * smooth(Math.min(ceiling - 28 - y, y - SEA + 28) / 14.) * Math.min(1, vaults);
      double open = Math.min(cut, Math.min((h - base) / 18., (roof - h) / 24.));
      double density = Math.max(grid[k], open);
      if (volcanic > 0) {
        // Splayed piers below each crossing, spurs descending from the vault.
        double radius = 8 + 7 * smooth((deck - h) / 36) + 8 * smooth((h - deck + 9) / 18);
        double pier = Math.max((tower - radius) / 7, (h - deck - 5) / 6);
        double bridge = Math.max(causeway, (Math.abs(h - deck) - 4.5) / 6);
        double root = Math.max((roof - h - 26 * rib) / 14., (.46 - rib) * 4);
        double rock = Math.min(Math.min(pier, bridge), root);
        if (rock < 0) density = Math.min(density, rock * volcanic);
      }
      grid[k] += gate * (density - grid[k]);
    }
  }

  static Block shore(long seed, int x, int z, Block original) {
    double field = noise(seed + 782, x, z, 27);
    if (field > .38) return MAGMA_BLOCK;
    if (field > .18) return BASALT;
    if (field > 0) return BLACKSTONE;
    return original;
  }
}
