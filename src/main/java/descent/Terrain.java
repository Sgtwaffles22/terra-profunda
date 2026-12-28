package descent;

import static descent.Geology.Field.*;
import static net.minecraft.world.level.block.Blocks.*;

import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;

public final class Terrain {
  private record Palette(
      Block rock, Block seam, Block floor, Block light, Block spire, Block plant) {}

  private static final Palette[] LAYERS = {
    new Palette(DEEPSLATE, TUFF, MOSS_BLOCK, SHROOMLIGHT, MOSS_BLOCK, SHORT_GRASS),
    new Palette(
        CALCITE, DEEPSLATE, CALCITE, PEARLESCENT_FROGLIGHT, AMETHYST_BLOCK, AMETHYST_CLUSTER),
    new Palette(TUFF, PACKED_ICE, PACKED_ICE, SEA_LANTERN, BLUE_ICE, null),
    new Palette(NETHERRACK, BLACKSTONE, CRIMSON_NYLIUM, SHROOMLIGHT, CRIMSON_STEM, CRIMSON_ROOTS),
    new Palette(BLACKSTONE, SOUL_SOIL, SOUL_SAND, GLOWSTONE, BONE_BLOCK, SOUL_FIRE),
    new Palette(BASALT, BLACKSTONE, BLACKSTONE, GLOWSTONE, BASALT, MAGMA_BLOCK)
  };
  private static final Map<ResourceKey<Biome>, Palette> NETHER =
      Map.of(
          Biomes.NETHER_WASTES,
              new Palette(NETHERRACK, BLACKSTONE, NETHERRACK, GLOWSTONE, null, FIRE),
          Biomes.CRIMSON_FOREST,
              new Palette(NETHERRACK, NETHERRACK, CRIMSON_NYLIUM, SHROOMLIGHT, null, CRIMSON_ROOTS),
          Biomes.WARPED_FOREST,
              new Palette(NETHERRACK, NETHERRACK, WARPED_NYLIUM, SHROOMLIGHT, null, WARPED_ROOTS),
          Biomes.SOUL_SAND_VALLEY,
              new Palette(SOUL_SOIL, SOUL_SAND, SOUL_SAND, GLOWSTONE, BONE_BLOCK, SOUL_FIRE),
          Biomes.BASALT_DELTAS,
              new Palette(BASALT, BLACKSTONE, BASALT, GLOWSTONE, BASALT, MAGMA_BLOCK));
  private static final Palette
      MUSHROOM = new Palette(TUFF, ANDESITE, MYCELIUM, SHROOMLIGHT, MUSHROOM_STEM, RED_MUSHROOM),
      JEWEL =
          new Palette(
              CALCITE,
              DIORITE,
              SMOOTH_BASALT,
              PEARLESCENT_FROGLIGHT,
              AMETHYST_BLOCK,
              AMETHYST_CLUSTER),
      LAKE = new Palette(DEEPSLATE, TUFF, CLAY, SEA_LANTERN, null, null),
      WOOD = new Palette(TUFF, ROOTED_DIRT, MOSS_BLOCK, SHROOMLIGHT, DARK_OAK_LOG, AZALEA),
      FROST = new Palette(PACKED_ICE, CALCITE, BLUE_ICE, SEA_LANTERN, BLUE_ICE, null),
      FISSURE = new Palette(BASALT, BLACKSTONE, MAGMA_BLOCK, SHROOMLIGHT, BASALT, null);
  private static final Map<String, Palette> CAVES =
      Map.of(
          "fungal_depths",
          MUSHROOM,
          "crystal_caverns",
          JEWEL,
          "subterranean_lakes",
          LAKE,
          "forgotten_forest",
          WOOD,
          "frozen_abyss",
          FROST,
          "magma_fissures",
          FISSURE);
  private static final Palette
      LIME = new Palette(CALCITE, DRIPSTONE_BLOCK, CALCITE, SEA_LANTERN, DRIPSTONE_BLOCK, null),
      GRANITIC = new Palette(GRANITE, ANDESITE, GRANITE, SHROOMLIGHT, null, null),
      STRIPED = new Palette(TUFF, DRIPSTONE_BLOCK, CLAY, SEA_LANTERN, null, null),
      ABYSS = new Palette(DEEPSLATE, BLACKSTONE, BLACKSTONE, PEARLESCENT_FROGLIGHT, BASALT, null),
      FRACTURE = new Palette(DEEPSLATE, GRANITE, TUFF, SHROOMLIGHT, null, null);
  private final int x0, z0, shift;
  private final long seed;
  private final ChunkAccess c;
  private final Strata profile;
  private final SplittableRandom rng;

  private Terrain(ChunkAccess c, long seed, Strata profile) {
    this.profile = profile;
    this.c = c;
    shift = (Depth.ORIGINAL - c.getMinBuildHeight()) >> 4;
    this.seed = seed;
    x0 = c.getPos().getMinBlockX();
    z0 = c.getPos().getMinBlockZ();
    rng = new SplittableRandom(hash(seed, x0, 0, z0));
  }

  public static void build(
      ChunkAccess c, long seed, StructureManager structures, RegistryAccess access, Strata source) {
    var terrain = new Terrain(c, seed, source);
    terrain.fill(source);
    Relief.land(c, seed, source, structures);
    if (!structures.shouldGenerateStructures() || !c.hasAnyStructureReferences()) return;
    var registry = access.registryOrThrow(Registries.STRUCTURE);
    var fortress = registry.get(BuiltinStructures.FORTRESS);
    var bastion = registry.get(BuiltinStructures.BASTION_REMNANT);
    for (var start :
        structures.startsForStructure(
            c.getPos(),
            s ->
                s == fortress
                    || s == bastion
                    || s instanceof descent.api.Landmark landmark && landmark.carve()
                    || StructureBridge.carves(source, s))) {
      for (var piece : start.getPieces())
        terrain.openCavern(
            piece.getBoundingBox(),
            start.getStructure() == fortress,
            start.getStructure() != fortress && (source.modern || start.getStructure() != bastion));
    }
  }

  // Carve only the local chunk, while the deep geology is still being generated.
  // Leave a floor for the bastion. Fortress bridges can extend their piers downward.
  private void openCavern(BoundingBox box, boolean bridge, boolean support) {
    boolean cave = !profile.integrated || box.minY() > profile.top();
    int ceiling = cave ? -68 : profile.top() - 1, bottom = cave ? profile.top() + 1 : -1951;
    if (box.maxY() > ceiling || box.minY() < bottom) return;
    int reach = bridge ? (profile.modern ? 11 : 8) : 6;
    if (!box.intersects(x0 - reach, z0 - reach, x0 + 15 + reach, z0 + 15 + reach)) return;
    int minX = Math.max(x0, box.minX() - reach), maxX = Math.min(x0 + 15, box.maxX() + reach);
    int minZ = Math.max(z0, box.minZ() - reach), maxZ = Math.min(z0 + 15, box.maxZ() + reach);
    for (int x = minX; x <= maxX; x++)
      for (int z = minZ; z <= maxZ; z++) {
        int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
        int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
        double margin =
            reach
                - Math.sqrt(dx * dx + dz * dz)
                + 2 * new NoiseColumn(x / 8., z / 8., 55).at(box.minY() / 9.);
        if (margin < 0) continue;
        int low = Math.max(bottom, box.minY() - (bridge ? (int) margin : 0));
        int high = Math.min(ceiling, box.maxY() + (int) (margin * 1.5));
        int localX = x - x0, localZ = z - z0;
        if ((support || profile.geo.enabled && bridge) && dx == 0 && dz == 0) {
          // A shallow shelf supports template floors suspended over an open cave.
          for (int y = low - 1;
              y >= Math.max(low - (profile.geo.enabled ? 56 : 3), bottom)
                  && (get(localX, y, localZ) == AIR
                      || profile.geo.enabled && get(localX, y, localZ) == LAVA);
              y--) put(localX, y, localZ, cave ? DEEPSLATE : NETHERRACK);
        }
        for (int y = low; y <= high; y++) put(localX, y, localZ, AIR);
      }
  }

  static long hash(long seed, int x, int y, int z) {
    long v = seed + x * 0x9E3779B97F4A7C15L + y * 0xD1B54A32D192ED03L + z * 0x94D049BB133111EBL;
    v = (v ^ (v >>> 30)) * 0xbf58476d1ce4e5b9L;
    v = (v ^ (v >>> 27)) * 0x94d049bb133111ebL;
    return v ^ (v >>> 31);
  }

  private static double fade(double t) {
    return t * t * (3 - 2 * t);
  }

  private static double mix(double a, double b, double t) {
    return a + (b - a) * t;
  }

  private double sample(int x, int y, int z, int salt) {
    return (hash(seed + salt, x, y, z) >>> 11) * 0x1.0p-52 - 1;
  }

  // Scan from bottom to top, sharing the same horizontal interpolation at the
  // upper face of one noise cell and the lower face of the next.
  private final class NoiseColumn {
    final int a, d, salt;
    final double u, w;
    int last = Integer.MIN_VALUE;
    double lower, upper;

    NoiseColumn(double x, double z, int salt) {
      a = (int) Math.floor(x);
      d = (int) Math.floor(z);
      u = fade(x - a);
      w = fade(z - d);
      this.salt = salt;
    }

    private double face(int b) {
      return mix(
          mix(sample(a, b, d, salt), sample(a + 1, b, d, salt), u),
          mix(sample(a, b, d + 1, salt), sample(a + 1, b, d + 1, salt), u),
          w);
    }

    double at(double y) {
      int b = (int) Math.floor(y);
      if (last != b) {
        lower = b == last + 1 ? upper : face(b);
        upper = face(b + 1);
        last = b;
      }
      return mix(lower, upper, fade(y - b));
    }
  }

  // Globally aligned four-block lattice. Preserve interpolation order and borders.
  private void densityColumn(double[] grid, int index, int x, int z) {
    int size = profile.modern ? profile.options.caves() : 0;
    double scale = 1 + size * .32;
    double threshold = profile.modern ? (profile.options.frequency() - 100) * .0034 : 0;
    var big = new NoiseColumn(x / (42. * scale), z / (42. * scale), 21);
    var detail = new NoiseColumn(x / 13., z / 13., 327);
    var first = new NoiseColumn(x / 25., z / 25., 338);
    var second = new NoiseColumn(x / 24., z / 24., 199);
    var halls = new NoiseColumn(x / 65., z / 65., 521);
    // One jittered chamber per 192-block cell. Radii stay inside their cell so adjacent
    // chunks agree even across the negative axes. A narrower chimney links two bands.
    int cx = Math.floorDiv(x, 192), cz = Math.floorDiv(z, 192);
    long key = hash(seed, cx, 431, cz);
    double dx = x - (cx * 192 + 80 + (key & 31)), dz = z - (cz * 192 + 80 + ((key >>> 5) & 31));
    double radial = dx * dx / 4096 + dz * dz / 3025;
    int center = -288 - (int) ((key >>> 10) & 511);
    double vent = 1 - (dx * dx + dz * dz) / 100;
    // Broad, winding vaults. Crosswise volcanic ribs leave bridges above the sea.
    double phase = (seed & 1023) * .006;
    double rift = Math.sin(x * .026 + phase) * 24 + Math.cos(z * .014 - phase) * 16;
    double ridge = Math.sin(z * .036 + phase + x * .011);
    // One tall nave with paired columns and a stone crossing. The arch
    // follows the same world lattice as the chamber, including its rim.
    double naveX = Math.abs(dx), naveZ = Math.abs(dz);
    double pier = Math.hypot(naveX - 28, naveZ - 20);
    double branch = Math.sin(z * .025 + phase) * 20 + Math.cos(x * .021 - phase) * 15;
    double link = Math.sin(x * .034 - phase - z * .013);
    int boundary = profile.top();
    var g = profile.geo;
    var region = g.enabled ? Relief.region(seed, x, z, g) : Relief.Region.SEDIMENTARY;
    double split = g.enabled ? Relief.fault(seed, x, z, g) : 0;
    boolean regional = g.get(REGIONS) > 0;
    double links = g.scale(LINKS),
        verticality = g.scale(VERTICAL),
        altitude = .52 + .48 * g.scale(HEIGHT);
    double sea = g.enabled ? g.scale(LAVA_SEAS) : 0,
        volume = g.scale(VAULTS),
        volcanic = g.scale(VOLCANISM);
    double basalt = g.enabled ? Relief.smooth((ridge + .6 * link - .44) * 2) : 0;
    double oceanAxis = g.enabled ? Relief.noise(seed + 191, x, z, 115) : 0;
    double tube = g.enabled ? Math.sin(x * .009 + phase) + Math.sin(z * .018 - phase) : 0;
    double chimney = g.enabled ? Relief.cone(seed, x, z, g) : 0;
    for (int y = -2000; y <= -64; y += 4, index += 25) {
      double shaft = Math.abs(first.at(y / 64.)) + Math.abs(second.at(y / 57.));
      double hall = Math.cos(y * .116 + halls.at(y / 125.) * 2.7);
      double fine = detail.at(y / 9.);
      double d =
          big.at(y / (21. * scale))
              + .43 * fine
              + .34 * hall
              - (y <= boundary ? .15 : .29)
              + threshold;
      d = Math.max(d, .25 - shaft + threshold * .6);
      if (y > profile.top()) {
        double height = (y - center) / 124.;
        d = Math.max(d, 1 - radial - height * height + .14 * fine);
        d = Math.max(d, Math.min(vent, 1 - Math.abs(y + 530) / 420.) + .09 * hall);
        if (profile.modern && radial < 1.6) {
          double h = (y - center) / ((137. + size * 23) * altitude);
          d = Math.max(d, 1.1 - radial * (1 - .09 * size) - h * h + .1 * fine);
          double pillar = 6 + 7 * h * h + fine * 1.8;
          double crossing = center - 28 - dx * dx * .006;
          if (Math.abs(h) < 1.05) {
            d = Math.min(d, (pier - pillar) * .22);
            if (naveZ < 10) d = Math.min(d, Math.max(naveZ - 6, Math.abs(y - crossing) - 4) * .23);
          }
        }
        if (y < profile.top() + 96) d += .12 * (profile.top() + 96 - y) / 96.;
      }
      if (profile.modern && profile.integrated && y < boundary - 4 && y > -1984) {
        int bands = Math.max(3, (1952 + boundary) / 56);
        double spacing = (1952. + boundary) / bands;
        double vertical = (boundary - y) / spacing;
        double a = (vertical - Math.floor(vertical) - .5) * spacing - rift * .30;
        double b = (vertical + .27 - Math.floor(vertical + .27) - .5) * spacing - branch * .32;
        double vault = 1.05 - a * a / 810. - 1.16 * ridge * ridge + .16 * hall;
        double connector = .88 - b * b / 510. - 1.22 * link * link + .16 * fine;
        double open = Math.min(1, Math.min((boundary - y - 4) / 10., (y + 1984) / 20.));
        d = Math.max(d, Math.max(vault, connector) - 1 + open + threshold);
      } else if (profile.integrated && profile.hadal && y < -1784 && y > -1984) {
        // Use vertically compact vaults with room for bridges and the sea.
        double axis = y > -1836 ? -1810 : y > -1898 ? -1869 : -1930;
        double dy = (y - axis - rift * .26) / 23.;
        d = Math.max(d, 1. - dy * dy - 1.28 * ridge * ridge + .18 * hall);
        if (y < -1940)
          d =
              Math.max(
                  d,
                  Math.min(1, Math.min((-1940 - y) / 10., (y + 1984) / 20.))
                      - .32
                      - .95 * ridge * ridge
                      + .12 * hall);
      } else if (!profile.hadal && y < -1032 && y > -1984) {
        double centerY = y > -1320 ? -1178 : y > -1660 ? -1486 : -1836;
        double halfHeight = y > -1320 ? 39 : y > -1660 ? 51 : 73;
        double dy = (y - centerY - rift) / halfHeight;
        double arch = 1. - dy * dy - 1.35 * ridge * ridge + .22 * hall;
        d = Math.max(d, arch);
        if (y < -1888) {
          double open = Math.min(1, Math.min((-1888 - y) / 30., (y + 1984) / 20.));
          d = Math.max(d, open - .29 - .95 * ridge * ridge + .12 * hall);
        }
      }
      if (g.enabled) {
        if (chimney > .87 && profile.integrated && Math.abs(y - boundary) < 130)
          d = Math.max(d, chimney - .925 + .02 * fine);
        if (y > boundary || !profile.integrated) {
          if (regional) {
            switch (region) {
              case LIMESTONE -> d = Math.max(d, .43 - .92 * shaft + .27 * hall);
              case GRANITE -> d -= .16;
              case ABYSSAL -> {
                if (y < -850) d += .29;
              }
              case CRYSTALLINE -> d += .045;
              case VOLCANIC ->
                  d = Math.max(d, .42 - Math.abs(tube) - Math.abs(Math.sin(y * .038 + ridge)));
              default -> {}
            }
          }
          d += .155 * (links - 1);
          d = Math.max(d, (.27 * verticality - shaft) * 1.5);
          if (split > 0)
            d = Math.max(d, split - .43 + fine * .14 - Math.abs(Math.sin(.006 * y + phase)) * .35);
          if (chimney > .87 && profile.integrated && y < boundary + 200)
            d = Math.max(d, chimney - .93 + .04 * hall);
        } else if (y > -1985 && y < boundary - 6) {
          d += .29 * (volume - 1);
          if (y < -1912 && sea > 0) {
            double ocean = sea * .58 - oceanAxis - Math.abs(y + 1959) * .018;
            d = Math.max(d, ocean + fine * .09);
            if (basalt > .22 && y < -1951 + basalt * 41 && y > -1978) d = Math.min(d, .22 - basalt);
          }
          if (volcanic > 0) {
            double ventAxis = Math.abs(tube) * .7 + Math.abs((y - boundary + 74) / 48.);
            d = Math.max(d, .88 * volcanic - ventAxis + fine * .13);
          }
        }
      }
      if (y >= -76) d -= 1.6 * (y + 76) / 12.;
      if (y <= -1984) d -= (-1984 - y) * .09;
      grid[index] = d;
    }
  }

  private static final boolean BATCH =
      Boolean.parseBoolean(System.getProperty("descent.batchSections", "true"));
  private final SectionBatch[] pending = new SectionBatch[(-64 - (-2000)) / 16];

  private void set(int x, int y, int z, BlockState b) {
    int index = (y + 2000) >> 4;
    if (index >= 0 && index < pending.length && pending[index] != null) {
      if (pending[index].write(x, y, z, b)) return;
      // A 17th palette entry or an unusual modded floor needs the normal path.
      pending[index].install(c.getSections(), index + shift);
      pending[index] = null;
    }
    c.getSection(index + shift).setBlockState(x, y & 15, z, b, false);
  }

  private void put(int x, int y, int z, Block b) {
    set(x, y, z, b.defaultBlockState());
  }

  private Block get(int x, int y, int z) {
    return c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z).getBlock();
  }

  private static double plane(double[] grid, int p, double u, double w) {
    return mix(mix(grid[p], grid[p + 1], u), mix(grid[p + 5], grid[p + 6], u), w);
  }

  // Cache the actual saved biome per 4x4x4 cell, avoiding a registry lookup per block.
  private final Palette[] underground = new Palette[16 * 484];

  private Palette material(int x, int y, int z) {
    if (y % 4 == 0 && (profile.hadal ? y == -1836 : (y == -1000 || y == -640 || y == -320)))
      return LAYERS[profile.terrainBand(y)];
    return underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)];
  }

  // Scratch holds no world references and is overwritten completely on every pass.
  private static final ThreadLocal<double[]> GRID =
      ThreadLocal.withInitial(() -> new double[485 * 25]);

  private void fill(Strata source) {
    var imported = new java.util.HashMap<ResourceKey<Biome>, Palette>();
    for (int y = -2000; y <= -68; y += 4)
      for (int z = 0; z < 16; z += 4)
        for (int x = 0; x < 16; x += 4) {
          var holder = c.getNoiseBiome((x0 + x) >> 2, y >> 2, (z0 + z) >> 2);
          var key = holder.unwrapKey().orElseThrow();
          if (!profile.integrated || y >= (profile.hadal ? profile.top() + 1 : -1000)) {
            Palette palette = LAYERS[profile.terrainBand(y + 1)];
            if (source.caves != null) {
              Block base = source.caves.floors.get(key);
              if (base != null)
                palette =
                    imported.computeIfAbsent(
                        key,
                        k -> {
                          var own =
                              k.location().getNamespace().equals("descent")
                                  ? CAVES.get(k.location().getPath())
                                  : null;
                          return own != null
                              ? own
                              : new Palette(DEEPSLATE, TUFF, base, SHROOMLIGHT, null, null);
                        });
            }
            underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)] = palette;
            continue;
          }
          Block floor = source.floor(key);
          underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)] =
              floor == null
                  ? NETHER.getOrDefault(key, LAYERS[profile.terrainBand(y)])
                  : imported.computeIfAbsent(
                      key, k -> new Palette(NETHERRACK, BLACKSTONE, floor, GLOWSTONE, null, null));
        }
    // Feather material changes across neighboring biome cells. Biome IDs
    // and the gameplay boundary stay exact.
    if (profile.modern) {
      for (int k = 1; k < 483; k++)
        for (int i = 0; i < 16; i++) {
          int idx = k * 16 + i;
          int y = k * 4 - 2000;
          long h = hash(seed + 7123, (x0 >> 2) + (i & 3), k, (z0 >> 2) + (i >> 2));
          if ((h & 7) < 2) underground[idx] = underground[idx + ((h & 8) == 0 ? -16 : 16)];
          if (profile.integrated && y > profile.top() && y < profile.top() + 88) {
            int weight = profile.top() + 88 - y;
            if (((h >>> 8) & 127) < weight)
              underground[idx] = ((h & 16) == 0 ? FISSURE : LAYERS[3]);
          }
        }
    }
    if (profile.geo.enabled && profile.geo.get(REGIONS) > 0) {
      for (int i = 0; i < 16; i++) {
        int wx = x0 + (i & 3) * 4, wz = z0 + (i >> 2) * 4;
        var reg = Relief.region(seed, wx, wz, profile.geo);
        for (int k = 1; k < 483; k++) {
          int y = k * 4 - 2000;
          if (y < profile.top() + 90 && profile.integrated) continue;
          int slot = k * 16 + i;
          Palette old = underground[slot];
          if (old != LAYERS[0] && old != LAYERS[1] && old != LAYERS[2]) continue;
          underground[slot] =
              switch (reg) {
                case LIMESTONE -> LIME;
                case GRANITE -> GRANITIC;
                case FAULT -> FRACTURE;
                case VOLCANIC -> FISSURE;
                case CRYSTALLINE -> JEWEL;
                case SEDIMENTARY -> STRIPED;
                case ABYSSAL -> y < -850 ? ABYSS : old;
              };
        }
      }
    }
    // Preserve existing modded terrain, specialized sections and the fluid layer.
    for (int i = 4; BATCH && i < pending.length; i++) {
      var section = c.getSection(i + shift);
      if (section.getClass() == LevelChunkSection.class
          && section.getStates().getClass() == PalettedContainer.class
          && section.hasOnlyAir()
          && !section.maybeHas(s -> s != AIR.defaultBlockState())) {
        pending[i] = new SectionBatch();
      }
    }
    double[] grid = GRID.get();
    for (int w = 0; w <= 4; w++)
      for (int u = 0; u <= 4; u++) densityColumn(grid, w * 5 + u, x0 + u * 4, z0 + w * 4);
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        for (int y = -64; y < -58; y++) if (get(x, y, z) == BEDROCK) put(x, y, z, DEEPSLATE);
        double u = (x & 3) * .25, w = (z & 3) * .25;
        int p = (z >> 2) * 5 + (x >> 2), space = 0;
        int offset = ((x0 + x) >> 3) + ((z0 + z) >> 3);
        if (profile.modern)
          offset = (int) Math.round(7 * Math.sin((x + x0) * .038) + 5 * Math.cos((z + z0) * .054));
        if (profile.geo.enabled) offset = (int) Math.round(offset * profile.geo.scale(BANDS));
        double top = plane(grid, 484 * 25 + p, u, w);
        for (int k = 483; k >= 0; k--) {
          double base = plane(grid, k * 25 + p, u, w);
          // Linear interpolation cannot cross zero when both endpoints are on the same side.
          // Keep the transition cell on the original path for lights, bedrock, lava and plants.
          if (k >= 13 && space > 0 && base > 0 && top > 0) {
            space += 4;
            top = base;
            continue;
          }
          Palette cell = underground[k * 16 + (z >> 2) * 4 + (x >> 2)];
          Palette bottom = material(x, -2000 + 4 * k, z);
          if (space == 0 && cell == bottom && top <= 0 && base <= 0 && pending[k >> 2] != null) {
            int lo = -2000 + 4 * k, start = Math.floorMod(lo + offset, 29);
            if ((start <= 1 || start >= 5 && start <= 25)
                && pending[k >> 2].solidRun(
                    x, lo, z, (start < 5 ? cell.seam : cell.rock).defaultBlockState())) {
              top = base;
              continue;
            }
          }
          for (int j = 3; j >= 0; j--) {
            int y = -2000 + 4 * k + j;
            // The exact boundary block belongs to the lower band.
            Palette palette = j == 0 ? bottom : cell;
            if (y == -2000 || (y <= -1997 && rng.nextInt(4) > y + 1999)) {
              put(x, y, z, shift == 0 ? BEDROCK : BLACKSTONE);
              continue;
            }
            if (mix(base, top, j * .25) > 0) {
              if (profile.integrated && y <= -1952) {
                put(x, y, z, LAVA);
                space = 0;
              } else {
                if (space == 0 && rng.nextInt(52) == 0 && y < -66) put(x, y + 1, z, palette.light);
                space++;
              }
              continue;
            }
            int seam = Math.floorMod(y + offset, 29);
            Block stone = seam < 5 ? palette.seam : palette.rock;
            if (space >= 12 && y > profile.top() + 10 && rng.nextInt(18) == 0) {
              int length = Math.min(space / 3, rng.nextInt(3, 14));
              for (int t = 0; t < length; t++)
                put(
                    x,
                    y + space - t,
                    z,
                    palette == FROST
                        ? BLUE_ICE
                        : palette == JEWEL ? AMETHYST_BLOCK : DRIPSTONE_BLOCK);
            }
            if (space > 0) {
              stone = palette.floor;
              if (space >= 4
                  && y > profile.top() + 10
                  && (palette == WOOD || palette == MUSHROOM || palette == JEWEL)
                  && ((x * 41 + z * 83 + y * 59) & 127) == 0)
                put(x, y + 1, z, descent.api.Links.bloom.get());
              else if (space >= 5
                  && palette.spire != null
                  && rng.nextInt(palette.floor == BASALT ? 9 : 34) == 0) {
                int h = rng.nextInt(2, Math.min(space, 9));
                for (int t = 1; t <= h; t++) put(x, y + t, z, palette.spire);
                if (palette == MUSHROOM || palette == WOOD) {
                  Block cap = palette == WOOD ? AZALEA_LEAVES : RED_MUSHROOM_BLOCK;
                  for (int a = Math.max(0, x - 1); a <= Math.min(15, x + 1); a++)
                    for (int b = Math.max(0, z - 1); b <= Math.min(15, z + 1); b++)
                      if (a <= x && b <= z)
                        set(
                            a,
                            y + h,
                            b,
                            cap == AZALEA_LEAVES
                                ? cap.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true)
                                : cap.defaultBlockState());
                }
                if (palette.spire == CRIMSON_STEM) put(x, y + h + 1, z, SHROOMLIGHT);
              } else if (space >= 2
                  && palette.plant != null
                  && rng.nextInt(palette.floor == MOSS_BLOCK ? 5 : 19) == 0)
                put(x, y + 1, z, palette.plant);
              space = 0;
            }
            put(x, y, z, stone);
          }
          top = base;
        }
      }
    for (int i = 4; BATCH && i < pending.length; i++) {
      if (pending[i] != null) pending[i].install(c.getSections(), i + shift);
      pending[i] = null;
    }
    if (shift != 0) abyss();
    if (profile.modern) {
      if (profile.geo.enabled) hydrology();
      if (profile.options.rivers() && profile.geo.get(RIVERS) > 0) {
        river(-264, 145, 823);
        river(-762, 208, 827);
        river(-1304, 244, 831);
      }
      cathedral();
      if (profile.integrated && profile.geo.get(VOLCANISM) > 0) magma();
    } else waterways();
    if (profile.integrated) underworld();
    double abundance =
        profile.geo.enabled
            ? profile.geo.scale(ORES) * (1 + .67 * Relief.fault(seed, x0 + 8, z0 + 8, profile.geo))
            : 1;
    for (int i = 0; i < Math.round(88 * abundance); i++) {
      int y = rng.nextInt(-1994, -76);
      vein(y, Descent.ore(profile.bandAt(y)), rng.nextInt(3, 7));
    }
    for (int i = 0; i < Math.round(55 * abundance); i++)
      vein(
          rng.nextInt(profile.top() + 6, -78),
          switch (rng.nextInt(10)) {
            case 0 -> DEEPSLATE_DIAMOND_ORE;
            case 1, 2 -> DEEPSLATE_GOLD_ORE;
            case 3, 4 -> DEEPSLATE_REDSTONE_ORE;
            default -> DEEPSLATE_IRON_ORE;
          },
          5);
    if (profile.integrated) {
      for (int i = 0; i < Math.round((profile.hadal ? 20 : 65) * abundance); i++)
        vein(
            rng.nextInt(-1980, profile.top() - 6),
            rng.nextBoolean() ? NETHER_GOLD_ORE : NETHER_QUARTZ_ORE,
            7);
      for (int i = 0; i < Math.round(3 * abundance); i++)
        vein(rng.nextInt(-1960, profile.hadal ? -1902 : -1680), ANCIENT_DEBRIS, 2);
    }
    boolean keep = profile.integrated && rng.nextInt(40) == 0;
    if (profile.options.ores())
      for (var rule : OreBridge.rules) {
        if (!profile.integrated && rule.high() <= -1000) continue;
        int low = Math.max(profile.height(rule.low()), c.getMinBuildHeight() + 6),
            high = profile.height(rule.high());
        if (low > high) continue;
        for (int i = 0; i < Math.round(rule.attempts() * abundance); i++) {
          int y = rng.nextInt(low, high + 1);
          var ore = rule.blocks().get(rng.nextInt(rule.blocks().size()));
          vein(y, ore, rule.size(), low, high);
        }
      }
    if (keep) outpost();
  }

  // An independent noise field keeps neighboring chunks continuous without consuming the
  // upper world's random stream. A solid basalt cap seals the former lava bottom.
  private void abyss() {
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int wx = x0 + x, wz = z0 + z;
        double tide = new NoiseColumn(wx / 22., wz / 22., 710).at(0);
        double ridge = new NoiseColumn(wx / 10., wz / 10., 711).at(0);
        double arch = new NoiseColumn(wx / 34., wz / 34., 712).at(0);
        long salt = hash(seed, wx, 732, wz);
        int floor = -2024 + (int) Math.round(3 * tide + 2 * ridge);
        int roof = -1999 + (int) Math.round(3 * arch + 2 * ridge);
        int spur = (salt & 63) == 0 ? 3 + (int) (salt >>> 8 & 7) : 0;
        int pendant = (salt >>> 12 & 31) == 0 ? 2 + (int) (salt >>> 18 & 7) : 0;
        int foot = Depth.BEYOND + (int) (salt >>> 24 & 3);
        for (int y = Depth.BEYOND; y <= -1994; y++) {
          int d = Math.min(y - floor, roof - y);
          Block block;
          if (y <= foot) block = BEDROCK;
          else if (d <= 0 || arch > .66 + .022 * d) {
            block =
                d == 0 && tide > .25
                    ? POLISHED_BASALT
                    : ((y + ((wx + wz) >> 3)) & 7) < 3 ? BLACKSTONE : BASALT;
            if (y <= -2002 && (hash(seed + 713, wx, y, wz) & 511) == 0) block = Descent.ore(6);
          } else if (y <= floor + spur)
            block = y == floor + spur ? Descent.PRISM.get() : AMETHYST_BLOCK;
          else if (y >= roof - pendant)
            block = y == roof - pendant ? Descent.PRISM.get() : CRYING_OBSIDIAN;
          else block = AIR;
          if (y >= -2000 || block != AIR) put(x, y, z, block);
        }
      }
  }

  // A dry bank surrounds every water column. Horizontal paths vary
  // independently of chamber noise and stay continuous across chunk borders.
  private void river(int level, int period, int salt) {
    if (profile.geo.enabled)
      period = (int) Math.round(period / Math.max(.4, profile.geo.scale(RIVERS)));
    double phase = (hash(seed, salt, 0, 0) & 65535) * .0001;
    for (int x = 0; x < 16; x++) {
      int wx = x + x0;
      double bend = Math.sin(wx * .024 + phase);
      double mid = period * .5 + 24 * bend + 9 * Math.sin(wx * .051 - phase);
      double lake = Math.max(0, Math.cos(wx * .018 - phase));
      double width = 4 + 17 * lake * lake * lake;
      for (int z = 0; z < 16; z++) {
        int wz = z + z0;
        double dist = Math.abs(Math.floorMod(wz, period) - mid);
        if (dist > width + 5) continue;
        int depth = (int) Math.floor((width - dist) * .42);
        int bed = depth >= 0 ? level - depth - 1 : level;
        for (int y = bed - 4; y <= bed; y++) put(x, y, z, y == bed ? CLAY : TUFF);
        for (int y = bed + 1; y <= level; y++) put(x, y, z, WATER);
        int air = 8 + (int) (width - dist);
        for (int n = 1; n <= air; n++) put(x, level + n, z, AIR);
        if (Math.floorMod(wx + salt, 106) == 0 && Math.floorMod(wz, period) == Math.round(mid)) {
          put(x, level + 32, z, CALCITE);
          put(x, level + 31, z, WATER);
          for (int n = 1; n <= 30; n++)
            set(x, level + n, z, WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        }
      }
    }
  }

  // Lined, bounded reservoirs. A cross-stream joins each river plane.
  private void hydrology() {
    var g = profile.geo;
    double phase = (seed & 65535) * .0001;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        int wx = x + x0, wz = z + z0;
        double basin = Relief.noise(seed + 444, wx, wz, 196),
            fracture = Relief.fault(seed, wx, wz, g);
        int lane = (int) (22 * Math.sin(wz * .017 + phase) + 149);
        int delta = Math.abs(Math.floorMod(wx, 320) - lane);
        if (profile.options.rivers() && g.get(RIVERS) > 0 && delta < 10) {
          for (int y = -264; y >= -1304; y -= (y == -264 ? 498 : 542)) {
            for (int i = -8; i <= 0; i++) put(x, y + i, z, delta < 6 && i >= -3 ? WATER : TUFF);
            for (int i = 1; i <= 10 - delta / 2; i++) put(x, y + i, z, AIR);
          }
          // A vertical spillway shared by all three levels.
          if ((wz & 511) < 7 && delta < 4) {
            for (int y = -1303; y < -264; y++)
              put(x, y, z, delta < 2 && (wz & 511) >= 2 && (wz & 511) < 5 ? WATER : CALCITE);
          }
        }
        if (g.get(SEAS) > 0 && basin > .74 - .31 * g.scale(SEAS))
          pool(x, z, -1030, Math.min(1, (basin - .74 + .31 * g.scale(SEAS)) * 5), false);
        if (g.get(AQUIFERS) > 0) {
          long h = hash(seed, wx >> 7, 1112, wz >> 7);
          double d = Math.hypot((wx & 127) - 64, (wz & 127) - 64);
          if (d < 43 && ((h >>> 17) & 255) < 105 * g.scale(AQUIFERS))
            pool(x, z, -437 - (int) (h & 63), 1 - d / 43, false);
        }
        if (fracture > .48 && g.get(VOLCANISM) > 0)
          pool(x, z, profile.integrated ? profile.top() + 137 : -1510, fracture - .48, true);
        if (profile.integrated && g.get(LAVA_SEAS) > 0) {
          double axis = Math.abs(Math.sin(.009 * wx + phase) + Math.sin(.018 * wz - phase));
          if (axis < .14 * g.scale(LAVA_SEAS))
            pool(x, z, -1920, 1 - axis / (.14 * g.scale(LAVA_SEAS)), true);
        }
      }
  }

  private void pool(int x, int z, int level, double depth, boolean lava) {
    int bed = level - (int) Math.round(depth * (lava ? 6 : 19));
    for (int y = bed - 4; y <= bed; y++) put(x, y, z, lava ? BLACKSTONE : CLAY);
    for (int y = bed + 1; y <= level; y++) put(x, y, z, lava ? LAVA : WATER);
    for (int y = 1; y < 3 + depth * (lava ? 9 : 32); y++) put(x, level + y, z, AIR);
  }

  private void cathedral() {
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int wx = x0 + x, wz = z0 + z;
        long h = hash(seed, Math.floorDiv(wx, 192), 431, Math.floorDiv(wz, 192));
        int dx = Math.floorMod(wx, 192) - 80 - (int) (h & 31);
        int dz = Math.floorMod(wz, 192) - 80 - (int) ((h >>> 5) & 31);
        int center = -288 - (int) ((h >>> 10) & 511);
        int radius =
            (Math.abs(dx) - 15) * (Math.abs(dx) - 15) + (Math.abs(dz) - 34) * (Math.abs(dz) - 34);
        if (radius > 25) continue;
        int y = center - 20;
        while (y > center - 210 && get(x, y, z) == AIR) y--;
        if (y <= center - 210 || !get(x, y, z).defaultBlockState().isSolid()) continue;
        int height = 6 + (int) ((h >>> 23) & 15) + (25 - radius) * 4 / 5;
        for (int n = 1; n <= height && get(x, y + n, z) == AIR; n++)
          put(
              x,
              y + n,
              z,
              n == height
                  ? Descent.PRISM.get()
                  : n % 11 == 0 ? PEARLESCENT_FROGLIGHT : AMETHYST_BLOCK);
      }
  }

  private void magma() {
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int wx = x + x0, wz = z + z0;
        long h = hash(seed, Math.floorDiv(wx, 96), 951, Math.floorDiv(wz, 96));
        double dx = Math.floorMod(wx, 96) - 36 - (h & 15),
            dz = Math.floorMod(wz, 96) - 36 - ((h >>> 4) & 15);
        double r = dx * dx / 484 + dz * dz / 196;
        if (profile.geo.enabled) r /= profile.geo.scale(VOLCANISM);
        if (r > 1.65) continue;
        int level = profile.top() + 47 + (int) ((h >>> 12) & 15);
        int roof = level + 2 + (int) ((1.65 - r) * 14);
        for (int y = level - 5; y <= level; y++)
          put(
              x,
              y,
              z,
              r < 1 && y > level - 3 ? LAVA : y == level && r < 1.2 ? MAGMA_BLOCK : BLACKSTONE);
        for (int y = level + 1; y < roof; y++) put(x, y, z, AIR);
        for (int y = roof; y < roof + 3; y++) put(x, y, z, BASALT);
        if (dx == 0 && dz == 0) {
          put(x, roof - 1, z, LAVA);
          for (int y = level + 1; y < roof - 1; y++)
            set(x, y, z, LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        }
      }
  }

  // A lined river follows a continuous meander. Wide bends form lakes, with a
  // waterfall on the inside of selected bends. Basalt pools sit above the Nether.
  private void waterways() {
    double phase = (seed & 65535) * .0001;
    for (int x = 0; x < 16; x++) {
      int wx = x + x0;
      double bend = Math.sin(wx * .027 + phase);
      double width = 4 + 12 * Math.pow(Math.max(0, bend), 4);
      double mid = 98 + 28 * bend + 12 * Math.sin(wx * .061 + phase);
      for (int z = 0; z < 16; z++) {
        int wz = z + z0;
        double dist = Math.abs(Math.floorMod(wz, 192) - mid);
        if (dist <= width + 4) {
          int y = -510, depth = (int) Math.floor((width - dist) * .38);
          boolean stream = depth >= 0;
          int bed = stream ? y - depth - 1 : y;
          for (int b = bed - 2; b <= bed; b++) put(x, b, z, b == bed ? CLAY : TUFF);
          for (int b = bed + 1; b <= y; b++) put(x, b, z, WATER);
          for (int b = 1; b <= 6 + (int) (width - dist); b++) put(x, y + b, z, AIR);
          if (Math.floorMod(wx, 100) == 0 && Math.floorMod(wz, 192) == Math.round(mid) && stream) {
            put(x, y + 25, z, GLOWSTONE);
            put(x, y + 24, z, WATER);
            for (int b = 1; b < 24; b++)
              set(x, y + b, z, WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
          }
        }
        long key = hash(seed, Math.floorDiv(wx, 96), 951, Math.floorDiv(wz, 96));
        double dx = Math.floorMod(wx, 96) - 36 - (key & 15),
            dz = Math.floorMod(wz, 96) - 36 - ((key >>> 4) & 15);
        double r = dx * dx / 400 + dz * dz / 121;
        if (r < 1.6) {
          int y = profile.top() + 66 - (int) ((key >>> 12) & 31);
          for (int t = -3; t <= 0; t++) put(x, y + t, z, t >= -1 && r < 1 ? LAVA : BLACKSTONE);
          for (int t = 1; t <= 16 - 8 * r; t++) put(x, y + t, z, AIR);
        }
      }
    }
  }

  // Separate random stream so decorating a cave does not reroll ore veins or outposts.
  private void underworld() {
    var random = new SplittableRandom(hash(seed, x0, 180, z0));
    for (int sample = 0; sample < 36; sample++) {
      int x = random.nextInt(1, 15), z = random.nextInt(1, 15);
      int y = random.nextInt(-1920, profile.top() - 30);
      for (int j = 0; j < 28; j++, y--) {
        if (get(x, y, z) != AIR || get(x, y - 1, z) == AIR) continue;
        if (!get(x, y - 1, z).defaultBlockState().isSolid()) break;
        int gap = 1;
        while (gap < 48 && get(x, y + gap, z) == AIR) gap++;
        if (gap < 9 || gap == 48) break;
        int reach = random.nextInt(3, Math.min(16, gap - 3));
        if (y > (profile.hadal ? -1836 : -1320)) {
          // Crimson tendrils descend from the roof, ending in a luminous bulb.
          for (int h = 1; h < reach; h++) put(x, y + gap - h, z, NETHER_WART_BLOCK);
          put(x, y + gap - reach, z, SHROOMLIGHT);
        } else if (y > (profile.hadal ? -1898 : -1660)) {
          // A rib rising from each side of an open corridor.
          if (x < 4 || x > 11 || z < 3 || z > 12) break;
          for (int dz = -2; dz <= 2; dz += 2) {
            for (int side : new int[] {-1, 1}) {
              for (int h = 0; h < 5; h++) {
                int a = x + side * (h < 3 ? 3 : 5 - h);
                if (get(a, y + h, z + dz) == AIR) put(a, y + h, z + dz, BONE_BLOCK);
              }
            }
            if (get(x, y + 4, z + dz) == AIR) put(x, y + 4, z + dz, BONE_BLOCK);
          }
        } else {
          // Glowing stalactites over the deep lava sea.
          for (int h = 1; h < reach; h++) {
            put(x, y + gap - h, z, BASALT);
            if (h > reach / 2) continue;
            for (var dir : Direction.Plane.HORIZONTAL) {
              int a = x + dir.getStepX(), b = z + dir.getStepZ();
              if (get(a, y + gap - h, b) == AIR) put(a, y + gap - h, b, BLACKSTONE);
            }
          }
          put(x, y + gap - reach, z, MAGMA_BLOCK);
        }
        break;
      }
    }
  }

  private void vein(int y, Block ore, int size) {
    vein(y, ore, size, -1995, -65);
  }

  private void vein(int y, Block ore, int size, int low, int high) {
    int x = rng.nextInt(2, 14), z = rng.nextInt(2, 14), b = profile.bandAt(y);
    for (int i = 0; i < size; i++) {
      Block t = get(x, y, z);
      Palette m = y < -1994 ? LAYERS[5] : material(x, y, z);
      if (t == m.rock || t == m.seam) put(x, y, z, ore);
      int axis = rng.nextInt(3), delta = rng.nextBoolean() ? 1 : -1;
      if (axis == 0) x = Math.clamp(x + delta, 0, 15);
      if (axis == 1) z = Math.clamp(z + delta, 0, 15);
      if (axis == 2 && y + delta >= low && y + delta <= high && profile.bandAt(y + delta) == b)
        y += delta;
    }
  }

  // A small nether-brick keep with wart beds and an active blaze cage.
  private void outpost() {
    int y = profile.hadal ? -1812 : -1110;
    for (int x = 1; x <= 14; x++)
      for (int z = 1; z <= 14; z++) {
        boolean wall = x == 1 || x == 14 || z == 1 || z == 14;
        boolean gate = (x >= 7 && x <= 8) || (z >= 7 && z <= 8);
        boolean pillar = (x == 3 || x == 12) && (z == 3 || z == 12);
        for (int h = 0; h <= 7; h++) {
          Block t = h == 0 || h == 7 || pillar || wall && !(gate && h <= 4) ? NETHER_BRICKS : AIR;
          if (wall && h == 5 && !gate) t = NETHER_BRICK_FENCE;
          if (pillar && h == 4) t = GLOWSTONE;
          put(x, y + h, z, t);
        }
        if ((x == 4 || x == 11) && z >= 5 && z <= 10) {
          put(x, y, z, SOUL_SAND);
          set(x, y + 1, z, NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
        }
      }
    put(8, y + 1, 8, SPAWNER);
    var be =
        new SpawnerBlockEntity(new BlockPos(x0 + 8, y + 1, z0 + 8), SPAWNER.defaultBlockState());
    be.setEntityId(EntityType.BLAZE, RandomSource.create(rng.nextLong()));
    c.setBlockEntity(be);
  }
}
