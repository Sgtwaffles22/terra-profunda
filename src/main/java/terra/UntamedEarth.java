package terra;

import static terra.Relief.*;
import static net.minecraft.world.level.block.Blocks.*;

import terra.Ascension.Profile;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Local relief on the Ascension surface. Surveys are bounded and never request chunks. */
final class UntamedEarth {
  static final int BASIN = 1,
      FLOW = 2,
      CONE = 3,
      ASH = 4,
      TONGUE = 5,
      CASCADE = 6,
      LAKE = 7,
      MORAINE = 8,
      INLET = 9,
      BEACH = 10,
      CLIFF = 11,
      STACK = 12,
      BRIDGE = 13,
      FOREST = 14,
      FLOWERS = 15,
      RIDGE = 16,
      ISLAND = 18,
      FLANK = 19,
      TALUS = 20,
      FROZEN = 21,
      GROTTO = 22,
      MELT = 23,
      DELTA = 24,
      SHINGLE = 25,
      OUTLET = 26,
      MESA = 27;
  private static final int CELL = 768;

  private record Site(int x, int z, int dx, int dz, int type, long salt, boolean arch, int course) {
    Site(int x, int z, int dx, int dz, int type, long salt, boolean arch) {
      this(x, z, dx, dz, type, salt, arch, 0);
    }
  }

  private static final Site EMPTY = new Site(0, 0, 0, 0, 0, 0, false);
  private final Site[] sites = new Site[256];
  private final long[] keys = new long[256];
  private final Geology geology;
  private final int generation;
  private final MountainOptions settings;
  private final Landforms rates;
  private final long seed;
  private final int ox, oz;
  private RiverBanks coastalShelf;

  // Two points can straddle a reef or a thin peninsula. Require a broad landward
  // approach both at the head of the inlet and beyond its outer slopes.
  private static boolean mainland(Climate.Sampler c, int x, int z, int dx, int dz) {
    for (int u = 110; u <= 310; u += 50) {
      int dry = 0;
      for (int v = -112; v <= 112; v += 56) {
        int a = x + dx * u - dz * v, b = z + dz * u + dx * v;
        if (land(c, a, b) > -.12 && depth(c, a, b) > .025) dry++;
      }
      if (dry < 3) return false;
    }
    return true;
  }

  UntamedEarth(MountainOptions settings, long seed, int generation, Geology geology) {
    this.geology = geology;
    this.generation = generation;
    this.settings = settings;
    this.seed = seed;
    rates = settings.untamed();
    ox = (int) (seed & 511);
    oz = (int) (seed >>> 10 & 511);
  }

  private static double land(Climate.Sampler c, int x, int z) {
    return c.continentalness().compute(new DensityFunction.SinglePointContext(x, 64, z));
  }

  private static double depth(Climate.Sampler c, int x, int z) {
    return c.depth().compute(new DensityFunction.SinglePointContext(x, 63, z));
  }

  private Site survey(Climate.Sampler c, RiverBanks rivers, int i, int j) {
    long h = Terrain.hash(seed, i, 7601, j);
    int cx = i * CELL - ox + CELL / 2, cz = j * CELL - oz + CELL / 2;
    boolean coast = (h >>> 8) % 100 < rates.coasts(),
        volcano = (h >>> 24) % 100 < rates.volcanoes(),
        glacier = (h >>> 40) % 100 < rates.glaciers();
    if (!coast && !volcano && !glacier) return EMPTY;
    for (int k = 0; k < 5; k++) {
      long a = Terrain.hash(h, k, 826, 0);
      int x = cx + (int) (a & 127) - 64, z = cz + (int) (a >>> 8 & 127) - 64;
      double v = land(c, x, z);
      if (coast && v > -.19 && v < .05) {
        for (int n = 0; n < 4; n++) {
          int dir = (n + (int) h) & 3,
              dx = dir == 0 ? 1 : dir == 1 ? -1 : 0,
              dz = dir == 2 ? 1 : dir == 3 ? -1 : 0;
          if (land(c, x - 154 * dx, z - 154 * dz) < -.21
              && depth(c, x - 154 * dx, z - 154 * dz) < -.02
              && land(c, x + 110 * dx, z + 110 * dz) > -.12
              && depth(c, x + 52 * dx, z + 52 * dz) > .035) {
            int course = generation >= 6
                    && geology.get(Geology.Field.INTENSITY) > 0
                    && (a >>> 33) % 100 < geology.get(Geology.Field.LANDFORMS)
                ? LivingPlanet.catchment(c, rivers, x, z, dx, dz) : 0;
            // A graded spring already passed the continuous inland stream survey.
            // Both kinds of site still use the local shoreline height limit.
            if (generation >= 11 && course == 0 && !mainland(c, x, z, dx, dz)) continue;
            return new Site(x, z, dx, dz, INLET, a,
                settings.caves() && headland(c, rivers, x, z, dx, dz), course);
          }
        }
      }
      if (generation >= 1 && volcano && (h & 3) == 0 && v < -.20 && v > -.36 && shelf(c, x, z))
        return new Site(x, z, 1, 0, ISLAND, a, false);
      if (v < -.025 || (!volcano && !glacier)) continue;
      double temp = c.temperature().compute(new DensityFunction.SinglePointContext(x, 96, z));
      int kind = glacier && temp < .09 ? TONGUE : volcano && temp > -.32 ? CONE : 0;
      if (kind == 0 || depth(c, x, z) < .06 || rivers.distance(c, x, z) < 94) continue;
      // Keep the caldera and the lake clear of channels including their lips.
      boolean clear = true;
      for (int m = 0; m < 8; m++) {
        int tx = x + ((m < 4 ? m : m + 1) % 3 - 1) * 49,
            tz = z + ((m < 4 ? m : m + 1) / 3 - 1) * 49;
        if (depth(c, tx, tz) < .035 || rivers.distance(c, tx, tz) < 52) {
          clear = false;
          break;
        }
      }
      if (clear) {
        int dx = (a & 1) == 0 ? 1 : 0, dz = 1 - dx;
        boolean outlet =
            generation >= 2 && kind == TONGUE && FrontierWaterways.outlet(c, rivers, x, z, dx, dz);
        return new Site(x, z, dx, dz, kind, a, outlet);
      }
    }
    return EMPTY;
  }

  // Decide for the whole span, so that neither a chunk edge nor a taper
  // can take away one side of a bridge while leaving its crown.
  private static boolean headland(
      Climate.Sampler c, RiverBanks rivers, int x, int z, int dx, int dz) {
    for (int along = 30; along <= 66; along += 6) {
      int side = 13 - (int) Math.round(14 * Math.sin(along * .021));
      for (int offset = -6; offset <= 6; offset += 6) {
        int px = x + dx * along - dz * (side + offset), pz = z + dz * along + dx * (side + offset);
        if (land(c, px, pz) < -.12 || depth(c, px, pz) < .005 || rivers.distance(c, px, pz) < 23)
          return false;
      }
    }
    return true;
  }

  // Never erect an island in deep water. Reject large drops, rivers and ice shelves.
  private static boolean shelf(Climate.Sampler c, int x, int z) {
    if (c.temperature().compute(new DensityFunction.SinglePointContext(x, 63, z)) < -.18)
      return false;
    for (int u = -48; u <= 48; u += 24)
      for (int v = -48; v <= 48; v += 24) {
        if (land(c, x + u, z + v) > -.18
            || depth(c, x + u, z + v) > -.01
            || Coastline.distance(c, x + u, z + v, true) > 96) return false;
      }
    return true;
  }

  private int scale(double height) {
    return Math.clamp(
        63 + (int) Math.round((height - 63) * (settings.peak() - 63) / 437.), 63, settings.peak());
  }

  private Profile form(int type, int bed, int water, int thickness, int from, int to) {
    int snow = settings.snow();
    return new Profile(
        bed,
        bed + water,
        Math.min(snow - 42, 218),
        snow,
        snow + 52,
        water > 0,
        0,
        false,
        thickness,
        from,
        to,
        false,
        type);
  }

  private Profile dry(int type, int y) {
    return form(type, y, 0, 0, 0, 0);
  }

  long volcano(Climate.Sampler c, RiverBanks rivers, int x, int z) {
    Site s = local(c, rivers, x, z);
    return s.type == CONE ? ((long) s.x << 32) | (s.z & 0xffffffffL) : Long.MIN_VALUE;
  }

  private Site local(Climate.Sampler c, RiverBanks rivers, int x, int z) {
    int i = Math.floorDiv(x + ox, CELL), j = Math.floorDiv(z + oz, CELL);
    int slot = (i & 15) | ((j & 15) << 4);
    long key = ((long) i << 32) | (j & 0xffffffffL);
    Site site = sites[slot];
    if (site == null || keys[slot] != key) {
      sites[slot] = site = survey(c, rivers, i, j);
      keys[slot] = key;
    }
    return site;
  }

  // The inner basin replaces the slope completely. Skip the original ridge
  // and support calculations only where the outer blend has weight one.
  Profile core(Climate.Sampler c, RiverBanks rivers, int x, int z) {
    Site site = local(c, rivers, x, z);
    if (site == EMPTY || site.type == INLET || site.type == ISLAND) return null;
    int dx = x - site.x, dz = z - site.z;
    if (dx * dx + dz * dz > 150 * 150 || rivers.distance(c, x, z) < 60) return null;
    if (generation >= 10 && site.type == TONGUE && dx * dx + dz * dz > 20 * 20) return null;
    if (dx * dx + dz * dz > 65 * 65 && land(c, x, z) < -.02) return null;
    int u = dx * site.dx + dz * site.dz, v = dz * site.dx - dx * site.dz;
    return site.type == CONE
        ? volcano(site.salt, u, v, x, z, null, 1)
        : ice(site, u, v, x, z, null, 1);
  }

  Profile apply(Climate.Sampler c, RiverBanks rivers, int x, int z, Profile p) {
    Site site = local(c, rivers, x, z);
    if (site != EMPTY) {
      int dx = x - site.x, dz = z - site.z;
      int u = dx * site.dx + dz * site.dz, v = dz * site.dx - dx * site.dz;
      double r2 = (double) u * u + (double) v * v;
      if (r2 < 290 * 290) {
        if (site.type == ISLAND) {
          if (r2 >= 46 * 46) return p;
          double r = Math.sqrt(r2) + 4 * noise(site.salt, x, z, 17);
          if (r >= 40 || Coastline.distance(c, x, z, true) > 99) return p;
          return dry(ISLAND, 64 + (int) (31 * smooth((40 - r) / 32) - 8 * smooth((10 - r) / 7)));
        }
        if (site.type == INLET) {
          // The same shore must form both sides of the blend. Mixing with the
          // unmodified mountain here made the solved cliff reappear at the edge.
          Profile coast =
              coast(c, site, u, v, x, z, p, Math.sqrt(r2), rivers.distance(c, x, z), land(c, x, z));
          if (site.course == 0) return coast;
          Profile stream =
              LivingPlanet.outlet(
                  settings,
                  site.course,
                  site.salt,
                  u,
                  v,
                  generation >= 8 ? coast : p,
                  geology,
                  generation);
          return stream == null ? coast : stream;
        }
        double weight =
            smooth((290 - Math.sqrt(r2)) / 138) * smooth((rivers.distance(c, x, z) - 17) / 43);
        if (weight > 0) {
          if (r2 > 65 * 65) {
            double outer = smooth((Math.sqrt(r2) - 65) / 42);
            weight *= 1 - outer * (1 - smooth((land(c, x, z) + .165) / .145));
          }
          if (generation >= 10 && site.type == TONGUE && r2 > 20 * 20) {
            // Spread the outer ice wall over a long shoulder. Keep the
            // surveyed lake and its meltwater outlet on their original bed.
            double edge = smooth((Math.sqrt(r2) - 20) / 87);
            double apron = smooth((u + 50) / 49.) * smooth((91 - Math.abs(v)) / 56.);
            if (!site.arch) apron *= smooth((127 - u) / 62.);
            edge *= 1 - apron;
            if (edge > 0) {
              double run = rivers.valleyWidth(c, x, z);
              double margin = smooth((run - 16) / (166 - 56 * settings.style().relief));
              weight = Math.min(weight, 1 - edge * (1 - margin));
            }
          }
          if (weight > 0) {
            if (site.type == CONE) return volcano(site.salt, u, v, x, z, p, weight);
            return ice(site, u, v, x, z, p, weight);
          }
        }
      }
    }
    return p.feature() == MESA ? p : habitat(p, x, z);
  }

  private Profile habitat(Profile p, int x, int z) {
    if (rates.habitats() == 0
        || p.bed() < 148
        || p.wet()
        || p.bank()
        || p.glacier() > 0
        || p.scree()
        || p.archRoof() > 0
        || p.bed() > p.snow() + 35) return p;
    double stand = noise(seed + 912, x, z, 64);
    if (generation >= 11 && settings.erosion()) {
      // Favor low sheltered stands, then fragment them into meadow and bare rock.
      double height = smooth((p.bed() - p.trees() + 74) / 88.);
      stand += .32 * height - .28 * (1 - height) + .15 * noise(seed + 916, x, z, 29);
    }
    if ((stand + 1) * 50 >= rates.habitats()) return p;
    int edge = p.trees() + (int) (noise(seed + 913, x, z, 69) * 23);
    if (generation >= 10) {
      // Break the forest into small sheltered stands below the rocky belt.
      double shelter = noise(seed + 914, x, z, 21);
      edge += (int) Math.round(22 * shelter - 9 * smooth((p.bed() - p.trees() + 42) / 42.));
    }
    int type =
        p.bed() > p.snow() - 20 || p.bed() > edge + 26
            ? RIDGE
            : p.bed() < edge - 18 && !p.meadow() ? FOREST : FLOWERS;
    return new Profile(
        p.bed(),
        p.surface(),
        p.trees(),
        p.snow(),
        p.ice(),
        false,
        0,
        type == FLOWERS,
        0,
        0,
        0,
        false,
        type);
  }

  private Profile volcano(long h, int u, int v, int x, int z, Profile p, double w) {
    double r = Math.hypot(u, v);
    double rock = noise(h + 2, x, z, 31) + .33 * noise(h + 3, x, z, 9);
    if (generation >= 10) rock *= .56 + .44 * settings.style().relief;
    double d = r + 12 * rock * smooth((r - 30) / 49);
    if (generation >= 1) d += smooth((r - 34) / 30) * (7 * noise(h + 430, x, z, 57) + u * .055);
    int floor = scale(288);
    if (r < 32 && w == 1) {
      double vein =
          Math.min(Math.abs(u + 6 * Math.sin(v * .16)), Math.abs(v - 10 * Math.sin(u * .086) - 7));
      if (r < 27 && vein < 1.65) return form(FLOW, floor - 2, 1, 0, 0, 0);
      return dry(BASIN, floor);
    }
    double lip = 409 + 37 * rock + 14 * noise(h + 5, x, z, 14);
    if (generation >= 1) {
      double notch =
          smooth((u - 8) / 36.) * smooth((31 - Math.abs(v - 8 * Math.sin(u * .05))) / 26);
      lip -= notch * 78;
      lip += 8 * noise(h + 691, x, z, 7);
      if (generation >= 10) {
        // Soften the raised rim away from the spillway. Preserve the plug and lava grade.
        lip -= (1 - settings.style().relief) * (1 - notch) * 22;
      }
    }
    double face =
        d < 68
            ? 288 + (lip - 288) * smooth((d - 32) / 36)
            : 67 + (lip - 67) * Math.pow(Math.max(0, (273 - d) / 205), 1.63);
    face +=
        smooth((d - 70) / 26) * smooth((245 - d) / 60) * (15 * rock + 4 * noise(h + 9, x, z, 8));
    if (generation >= 1) {
      double channel = Math.abs(v - 8 * Math.sin(u * .05));
      if (generation >= 6 && u >= 67 && u <= 163 && channel < 11 && w > .9) {
        // Leave a raised rim on either side and a basalt plug at the toe.
        double cut = 309 - 1.61 * (u - 72);
        int bed = scale(cut);
        if (u > 71 && u < 159 && w > .98 && channel < 1.8)
          return new Profile(
              bed - 3, bed, 120, settings.snow(), 500, true, 3, false, 0, 0, 0, false, FLANK);
        double margin = Math.max(0, channel - 1.8);
        double rim = cut + 3 + margin * 1.8;
        double blend =
            smooth((11 - channel) / 7)
                * smooth(Math.min(u - 67, 163 - u) / 4.)
                * smooth((w - .9) / .075);
        return dry(CONE, blend(p, scale(face + (rim - face) * blend), w));
      }
      if (generation < 6 && u > 71 && u < 159 && w > .98 && channel < 7) {
        int bed = scale(309 - 1.61 * (u - 72) + Math.max(0, channel - 1.8) * 4);
        if (channel < 1.8)
          return new Profile(
              bed - 3, bed, 120, settings.snow(), 500, true, 3, false, 0, 0, 0, false, FLANK);
        face = Math.min(face, 309 - 1.61 * (u - 72) + 4 * channel);
      }
      double columns = noise(h + 174, x >> 2, z >> 2, 1);
      double amplitude = generation >= 10 ? 2 + 4 * settings.style().relief : 6;
      face += smooth((d - 74) / 22) * smooth((154 - d) / 38) * columns * amplitude;
    }
    int y = blend(p, scale(face), w);
    if (y <= 64 || w < .01) return p;
    return dry(d < 161 ? CONE : ASH, y);
  }

  private int blend(Profile p, int target, double w) {
    if (w == 1) return target;
    int base = Math.max(63, p.surface());
    return Math.clamp((int) Math.round(base + (target - base) * w), 63, settings.peak());
  }

  private Profile ice(Site site, int u, int v, int x, int z, Profile p, double w) {
    long h = site.salt;
    double wall = noise(h + 25, x, z, 38) + .29 * noise(h + 26, x, z, 9);
    double across = v + 12 * Math.sin(u * .026) + 4 * noise(h + 28, x, z, 41);
    double d = Math.abs(across);
    double end = smooth((u - 69) / 72);
    double flutes = noise(h + 33, 0, v, 4);
    double broken = noise(h + 34, x, z, 9) + .28 * noise(h + 35, x, z, 4);
    double lip, floor, ridge;
    if (generation < 10) {
      double bank = smooth((d - 20) / 78);
      if (generation >= 7 && geology.get(Geology.Field.INTENSITY) > 0) {
        // Flat glacial trough, rounded foot and steep outer wall.
        double t = Math.clamp((d - 24) / 74., 0, 1);
        bank = smooth(t * t * (1.46 - .46 * t));
      }
      lip = 8 * noise(h + 32, 0, v, 14) + 4.5 * flutes - 4;
      double drop =
          settings.waterfalls() ? smooth((lip - u) / (9 + 4 * flutes)) : smooth((lip - u) / 53);
      floor = 206 + drop * (67 + 11 * broken + 4 * flutes) + Math.max(0, -u) * .55;
      ridge = bank * (169 + wall * 54 + broken * 19) + end * (58 + 32 * wall);
    } else {
      // The icefall belongs to the tongue. Carrying its short drop across the
      // whole glacier used to turn even gentle mountain shoulders into walls.
      double relief = settings.style().relief;
      double flank = smooth((d - 14) / 45);
      double shoulder = smooth((d - 20) / (113 - 30 * relief));
      double roll = noise(h + 39, x, z, 82);
      lip = 5 * noise(h + 32, 0, v, 27) + (1 + 2 * relief) * flutes - 4;
      double run = settings.waterfalls() ? 22 - 11 * relief : 60;
      double icefall = smooth((lip - u) / run);
      double slope = smooth((-u + 8 * roll) / (75 - 25 * relief));
      double drop = icefall + flank * (slope - icefall);
      floor = 206 + drop * (67 + 6 * roll + (2 + 4 * relief) * broken)
          + Math.max(0, -u) * .55;
      ridge = shoulder * (184 + 20 * roll + (9 + 25 * relief) * wall + (2 + 7 * relief) * broken)
          + end * (58 + 16 * roll + 10 * relief * wall);
    }
    int y = blend(p, scale(floor + ridge), w);
    if (y <= 64 || w < .01) return p;
    if (w == 1
        && u > lip + 1
        && Math.pow(generation >= 10 ? (u - 32) / 30.0 : (u - 32) / 30, 2) + Math.pow(d / 19, 2) < 1 + .14 * broken) {
      int lake = scale(205);
      if (generation >= 1 && noise(h + 67, x, z, 16) + d * .019 > .43)
        return form(FROZEN, lake, 0, 0, 0, 0);
      return form(LAKE, lake - 4, 4, 6, 0, 0);
    }
    if (site.arch && generation >= 2 && w > .3) {
      Profile stream = FrontierWaterways.melt(settings, h, u, v, y, generation);
      if (stream != null) return stream;
    }
    if (w > .72 && u < lip + 2 && d < 29 + 5 * wall && u > -192) {
      int fall = settings.waterfalls() && u > lip - 15 ? CASCADE : TONGUE;
      double seam = Math.abs(noise(h + 14, x, z, 21) + .28 * noise(h + 16, x, z, 8));
      if (fall == TONGUE && u < -22 && seam < .084) {
        if (generation < 10) y -= Math.min(18, (int) ((.084 - seam) * 248));
        else y -= (int) Math.round((5 + 8 * settings.style().relief) * smooth((.084 - seam) / .084)
            * smooth((-22 - u) / 14.) * smooth((29 + 5 * wall - d) / 8));
      }
      int from = 0, to = 0;
      if (settings.caves()
          && (Math.abs(u + 40 + 3 * Math.sin(v * .15)) < 5
              || (u >= -41 && Math.abs(across - 2 * Math.sin(u * .24)) < 5))
          && y > scale(219) + 10) {
        from = scale(217);
        to = from + 8;
        if (generation >= 1) {
          to += Math.round(2 * broken);
          if ((Terrain.hash(h, x, 882, z) & 15) == 0) to -= 3;
          to = Math.clamp(to, from + 3, y - 5);
        }
      }
      return form(fall, y, 0, Math.max(32, y - scale(200)), from, to);
    }
    return dry(MORAINE, y);
  }

  private Profile coast(
      Climate.Sampler climate,
      Site s,
      int u,
      int v,
      int x,
      int z,
      Profile p,
      double radius,
      double distance,
      double continental) {
    long h = s.salt;
    double stone = noise(h + 74, x, z, 24) + .3 * noise(h + 75, x, z, 7);
    double axis = v + 14 * Math.sin(u * .021);
    double side = Math.hypot(axis, Math.max(0, u - 102));
    double width = 27 + Math.max(0, 50 - u) * .14 + 4 * stone;
    boolean sculpt = generation >= 7 && geology.get(Geology.Field.INTENSITY) > 0;
    if (sculpt) width += smooth((100 - u) / 96.) * (6 + 3 * noise(h + 919, x, z, 20));
    double shore = side - width;
    if (u < -205 || radius >= 270) return p;
    // Only high ground on the landward side can support a rock spur.
    // Keep the open ocean clear even when the shoreline bends back into the inlet.
    if (continental <= -.19) return p;
    double ground = smooth((continental + .19) / .09);
    // A portal through the headland, anchored at both ends of a rock spur.
    if (s.arch
        && u > 22
        && u < 76
        && Math.abs(axis - 13) < 7.5 + 2 * stone + Math.min(2, Math.abs(u - 48) / 10.)
        && distance > 18) {
      double span = Math.abs(u - 48 + (generation > 0 ? 2.6 * stone + .21 * (axis - 13) : 0));
      int top =
          scale(
              116
                  + 16 * stone
                  - .94 * span
                  + 7 * noise(h + 41, x, z, 6)
                  - .22 * (axis - 13) * (axis - 13));
      if (span < 11 && top > 73) {
        double scallop = sculpt ? 3 * noise(h + 783, x, z, 8) + 2 * stone : 0;
        int roof = Math.min(top - 6, scale(86 + scallop - 13 * Math.pow(span / 11, 2)));
        if (roof > 65) return form(BRIDGE, top, 0, 0, 63, roof);
      }
      return dry(BRIDGE, top);
    }
    double stack = Math.hypot(u - 77, axis + 12);
    if (ground > .85 && stack < 7 + 1.5 * stone && distance > 20)
      return dry(STACK, scale(114 - 3 * stack + 6 * stone));
    if (shore <= 0) {
      int bed = 62 - (int) Math.clamp(Math.ceil(-shore * .56), 1, 9);
      return form(INLET, bed, 62 - bed, 0, 0, 0);
    }
    if (generation >= 6
        && shore > 0
        && shore < 15
        && ground > .85
        && distance > 20
        && Math.abs(noise(h + 949, x, z, 13)) < .17
        && geology.get(Geology.Field.INTENSITY) > 0) return form(INLET, 60, 2, 0, 0, 0);
    double w =
        ground
            * smooth((270 - radius) / 110)
            * smooth((u + 205) / 92)
            * smooth((distance - 14) / 37);
    if (w == 0) return p;
    double cove = smooth((u - 58) / 61) * smooth((22 - axis) / 35);
    double beach = 3 + cove * 17 + 2 * stone;
    if (sculpt) beach += 2.6 * noise(h + 784, x, z, 13);
    double crag = sculpt ? 18 * noise(h + 785, x, z, 16) + 7 * noise(h + 786, x, z, 6) : 0;
    int y =
        blend(
            p,
            scale(
                64
                    + Math.max(0, shore) * .31
                    + (158 + 47 * stone + crag)
                        * smooth((shore - beach) / (29 + cove * 57))
                        * smooth((165 - shore) / 85)),
            w);
    if (generation >= 11 && y > Math.max(63, p.surface())) {
      // The river mask alone misses native sea-level water on low coasts.
      // Limit *added* headland height independently of the inland ridge.
      if (coastalShelf == null) coastalShelf = new RiverBanks(true, true, .105);
      double run = coastalShelf.valleyWidth(climate, x, z);
      double ceiling = RiverBanks.rolling(y, run + 8);
      y = Math.max(p.surface(), (int) Math.floor(ceiling));
      if (y <= p.surface()) return p;
    }
    if (y < 64) return p;
    if (generation >= 1
        && settings.caves()
        && y > 89
        && shore < beach + 19
        && Math.abs(noise(h + 781, x, z, 37)) < .35) {
      int roof = Math.min(y - 7, scale(76 + 6 * stone));
      if (roof > 66) return form(GROTTO, y, 0, 0, 63, roof);
    }
    return dry(shore < beach ? BEACH : CLIFF, y);
  }

  static Block crust(Profile p, long seed, int x, int z, int generation) {
    double patch = noise(seed + 438, x, z, 11);
    return switch (p.feature()) {
      case MESA -> LivingPlanet.band(x, p.bed(), z);
      case OUTLET, MELT -> patch > 0 ? GRAVEL : generation >= 10 && p.bed() < 130 ? SAND : ANDESITE;
      case DELTA -> patch > .35 ? CLAY : GRAVEL;
      case SHINGLE -> patch > 0 ? GRAVEL : STONE;
      case GROTTO -> ANDESITE;
      case FROZEN -> ICE;
      case ISLAND -> patch > .23 ? BASALT : BLACKSTONE;
      case TALUS -> generation >= 11 && patch > .22 ? GRAVEL
          : generation >= 7 && patch < -.28 ? TUFF : patch < 0 ? ANDESITE : COBBLESTONE;
      case FLANK, FLOW -> MAGMA_BLOCK;
      case BASIN -> patch > .36 ? MAGMA_BLOCK : patch < -.39 ? BLACKSTONE : BASALT;
      case CONE -> patch > .24 ? BLACKSTONE : patch < -.5 ? TUFF : BASALT;
      case ASH -> patch > .32 ? COARSE_DIRT : patch < -.2 ? TUFF : BLACKSTONE;
      case LAKE -> PACKED_ICE;
      case TONGUE, CASCADE ->
          generation > 0 && p.archRoof() > 0
              ? BLUE_ICE
              : generation > 0 && p.feature() == TONGUE && patch < -.42
                  ? SNOW_BLOCK
                  : patch > .03 ? BLUE_ICE : PACKED_ICE;
      case MORAINE -> p.bed() > p.snow() + patch * 25 ? SNOW_BLOCK : patch < -.3 ? ANDESITE : STONE;
      case INLET, BEACH -> patch < -.2 ? GRAVEL : SAND;
      case CLIFF, STACK, BRIDGE -> patch > .24 ? ANDESITE : patch < -.38 ? TUFF : STONE;
      case FOREST, FLOWERS ->
          generation > 0 && p.feature() == FOREST && patch < -.34 ? PODZOL : GRASS_BLOCK;
      case RIDGE -> p.bed() > p.snow() + patch * 26 ? SNOW_BLOCK : patch < -.14 ? ANDESITE : STONE;
      default -> throw new IllegalArgumentException("Unknown landform");
    };
  }
}
