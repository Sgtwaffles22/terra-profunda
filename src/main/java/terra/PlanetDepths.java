package terra;

import static terra.Geology.Field.*;
import static terra.Relief.*;

/** A continuous set of galleries links chambers across 512-block cells. */
final class PlanetDepths {
  static final int LAKE = -1088;

  private PlanetDepths() {}

  static boolean active(long key, Strata s) {
    return (key >>> 40) % 150 < s.geo.get(LANDFORMS) * s.options.frequency() / 100;
  }

  static double chamber(long seed, int x, int z, Strata s) {
    double u = Math.floorMod(x, 512) - 256, v = Math.floorMod(z, 512) - 256;
    if (Math.abs(u) > 196 || Math.abs(v) > 196) return 0;
    long key = Terrain.hash(seed, x >> 9, 607, z >> 9);
    if (!active(key, s)) return 0;
    double r = (111 + 11 * s.options.caves()) * (.8 + .2 * s.geo.scale(INTENSITY));
    return 1
        - Math.hypot(u + 13 * noise(seed + 610, x, z, 48), v + 18 * noise(seed + 611, x, z, 66))
            / r;
  }

  static void shape(
      double[] grid, int index, int x, int z, int low, int high, int stride, long seed, Strata s) {
    Geology g = s.geo;
    double strength = g.scale(INTENSITY);
    if (strength == 0 || g.get(LANDFORMS) == 0) return;
    double u = Math.floorMod(x, 512) - 256, v = Math.floorMod(z, 512) - 256;
    double room = chamber(seed, x, z, s);
    boolean sculpt = s.options.generation() >= 7;
    double width = 9 + 5 * g.scale(LINKS);
    double links = 0;
    if (g.get(LINKS) > 0 && (Math.abs(u) < 100 || Math.abs(v) < 100)) {
      double a = Math.abs(u + 57 * noise(seed + 625, 0, z, 119));
      double b = Math.abs(v + 55 * noise(seed + 626, x, 0, 116));
      links = 1 - Math.min(a, b) / width;
      if (g.get(LANDFORMS) < 100)
        links = Math.min(links, g.scale(LANDFORMS) - .45 + noise(seed + 280, x, z, 470));
    }
    if (room <= 0 && links <= 0) return;
    double ceiling = 48 + 67 * g.scale(HEIGHT) * strength + 25 * noise(seed + 615, x, z, 65);
    double trail = 26 + 15 * noise(seed + 614, x, z, 97);
    double pillar =
        Math.hypot(
            Math.abs(u) - 43 + 4 * noise(seed + 459, x, z, 16),
            Math.abs(v) - 43 + 4 * noise(seed + 460, x, z, 12));
    double deck = 0, arch = 0, bridge = 0, clearance = 9 + 5 * g.scale(VERTICAL);
    if (sculpt && room > 0) {
      // Sample once per four-block lattice node. The same density lattice is
      // evaluated for both sides of a chunk boundary, including at negative X/Z.
      long key = Terrain.hash(seed, x >> 9, 607, z >> 9);
      double along = (key & 1) == 0 ? u : v, across = (key & 1) == 0 ? v : u;
      double bend = noise(seed + 9083, x, z, 39);
      double rib = 1 - smooth(Math.abs(Math.sin((along + 13 * bend) * .103)) / .64);
      double cornice = smooth(room / .35);
      ceiling -=
          Math.min(ceiling * .29, (6 + 14 * rib + 5 * bend) * Math.min(1.3, strength)) * cornice;
      pillar += 3 * bend;
      // Tie one arch into a pair of the existing four pillars. Taper the
      // opening near both piers and leave clearance below the vault.
      if ((key & 4) != 0 && Math.abs(along) <= 52 && g.get(LINKS) > 0) {
        double end = smooth((Math.abs(along) - 26) / 17);
        double axis = ((key & 2) == 0 ? 43 : -43) + (1 - end) * 6 * bend;
        double lateral = Math.abs(across - axis);
        deck = 31 + 3 * bend - 7 * end;
        arch = deck - 7 - 15 * end;
        bridge = (6 + 6 * end - lateral) / 5;
      }
      if (links > 0) {
        trail += 2 * bend * cornice;
        clearance += 5 * cornice;
      }
    }
    for (int y = Math.max(LAKE - 28, low); y <= Math.min(high, LAKE + 292); y += 4) {
      int slot = index + ((y - low) >> 2) * stride;
      double h = y - LAKE;
      double tunnel = Math.min(links, 1 - Math.abs(h - trail) / clearance);
      double cavern =
          Math.min(room, Math.min((h + 6) / 24, (ceiling * Math.min(1, room * 2.25) - h) / 25));
      if (cavern > 0 && pillar < 28)
        cavern =
            Math.min(
                cavern,
                (pillar - 7 - 6 * smooth((19 - h) / 19) - 13 * smooth((h / ceiling - .6) * 2.5))
                    / 9);
      double cut = Math.max(tunnel, cavern);
      if (cut > 0) grid[slot] = Math.max(grid[slot], cut);
      if (bridge > 0 && h >= arch && h <= deck) {
        double stone = Math.min(bridge, Math.min((h - arch + 1) * .35, (deck - h + 1) * .35));
        grid[slot] = Math.min(grid[slot], -stone);
      }
      if (room > .13 && h <= -6 && h >= -24) grid[slot] = Math.min(grid[slot], -.84);
      if (room > .23 && pillar < 9 && h >= -6 && h < ceiling)
        grid[slot] = Math.min(grid[slot], -.74);
    }
  }
}
