package terra;

import terra.internal.terracore.WorldHash;
import static terra.Geology.Field.*;
import static net.minecraft.world.level.block.Blocks.*;

import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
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
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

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
  private final Support support;
  private final Strata profile;
  private BiomeRegions regions;
  private final NormalNoise cheese, tunnelA, tunnelB;
  private final int caveBottom;
  private final SplittableRandom rng;

  private Terrain(ChunkAccess c, long seed, Strata profile, RandomState state) {
    this.profile = profile;
    caveBottom = profile.integrated ? profile.top() + 1 : -1993;
    cheese = profile.naturalCaves ? state.getOrCreateNoise(Noises.CAVE_CHEESE) : null;
    tunnelA = profile.naturalCaves ? state.getOrCreateNoise(Noises.SPAGHETTI_3D_1) : null;
    tunnelB = profile.naturalCaves ? state.getOrCreateNoise(Noises.SPAGHETTI_3D_2) : null;
    this.c = c;
    support = Support.begin(c);
    shift = (Depth.ORIGINAL - c.getMinBuildHeight()) >> 4;
    this.seed = seed;
    x0 = c.getPos().getMinBlockX();
    z0 = c.getPos().getMinBlockZ();
    rng = new SplittableRandom(hash(seed, x0, 0, z0));
  }

  public static void build(
      ChunkAccess c, long seed, StructureManager structures, WorldGenRegion region, Strata source) {
    var state = region.getLevel().getChunkSource().randomState();
    var terrain = new Terrain(c, seed, source, state);
    // Match Minecraft's seeded, fuzzy biome edges on exposed floors. Query the source
    // beyond the local chunk instead of asking the server to load neighbours.
    var sampler = state.sampler();
    var manager =
        source.continuous
            ? region
                .getBiomeManager()
                .withDifferentSource(
                    (x, y, z) ->
                        (x >> 2) == c.getPos().x && (z >> 2) == c.getPos().z
                            ? c.getNoiseBiome(x, y, z)
                            : source.getNoiseBiome(x, y, z, sampler))
            : null;
    if (source.continuous) terrain.regions = BiomeRegions.at(Strata.climateSalt(sampler));
    boolean keep;
    var cells = PALETTES.get();
    if (cells == null) cells = new Palette[16 * 484];
    else PALETTES.set(null);
    terrain.underground = cells;
    try {
      keep = terrain.fill(source, manager, sampler);
      if (source.options.ores())
        terrain.extraVeins(DeepOres.plan(region.registryAccess(), source).extras);
    } finally {
      terrain.underground = null;
      java.util.Arrays.fill(cells, null);
      PALETTES.set(cells);
    }
    if (!structures.shouldGenerateStructures()) return;
    if (keep) {
      // Reserve the whole cavern around nearby structures before placing any
      // keep blocks. Later carving and template placement can cut away a base.
      boolean reserved =
          c.hasAnyStructureReferences()
              && structures.startsForStructure(c.getPos(), s -> true).stream()
                  .anyMatch(
                      start -> {
                        var box = start.getBoundingBox();
                        return box.minY() <= source.top() && box.maxY() >= NetherTerrain.SEA;
                      });
      if (!reserved) {
        int floor = new OutpostSite(c).find(source.top());
        if (floor != OutpostSite.NONE) terrain.outpost(floor);
      }
    }
    if (!c.hasAnyStructureReferences()) return;
    var registry = region.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var fortress = registry.get(BuiltinStructures.FORTRESS);
    var bastion = registry.get(BuiltinStructures.BASTION_REMNANT);
    for (var start :
        structures.startsForStructure(
            c.getPos(),
            s ->
                s == fortress
                    || s == bastion
                    || s instanceof terra.api.Landmark landmark && landmark.carve()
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
        if ((support || profile.geo.enabled && bridge && !profile.continuous)
            && dx == 0
            && dz == 0) {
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
    return WorldHash.at(seed, x, y, z);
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
    int a, d, salt;
    double u, w;
    int last = Integer.MIN_VALUE;
    double lower, upper;

    NoiseColumn(double x, double z, int salt) {
      reset(x, z, salt);
    }

    void reset(double x, double z, int salt) {
      last = Integer.MIN_VALUE;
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
        // Density rises, but the material pass walks down. Reuse the
        // common face in either direction, including negative coordinates.
        double oldLower = lower;
        lower = b == last + 1 ? upper : face(b);
        upper = b == last - 1 ? oldLower : face(b + 1);
        last = b;
      }
      return mix(lower, upper, fade(y - b));
    }
  }

  // A collision only costs a new calculation. Synchronize the copy, never the noise
  // work. These buffers never reference a chunk, level, or another worker's grid.
  static final class Edge {
    private long seed;
    private int x, z;
    private NormalNoise cheese, first, second;
    private NetherTerrain nether;
    private final double[] column = new double[485];
    private boolean valid;

    synchronized boolean load(Terrain t, int x, int z, NetherTerrain n, double[] grid, int index) {
      if (!valid
          || this.x != x
          || this.z != z
          || seed != t.seed
          || cheese != t.cheese
          || first != t.tunnelA
          || second != t.tunnelB
          || nether != n) return false;
      for (double v : column) {
        grid[index] = v;
        index += 25;
      }
      return true;
    }

    synchronized void save(Terrain t, int x, int z, NetherTerrain n, double[] grid, int index) {
      this.x = x;
      this.z = z;
      seed = t.seed;
      cheese = t.cheese;
      first = t.tunnelA;
      second = t.tunnelB;
      nether = n;
      for (int k = 0; k < column.length; k++, index += 25) column[k] = grid[index];
      valid = true;
    }
  }

  // Globally aligned four-block lattice. Preserve interpolation order and borders.
  private void densityColumn(double[] grid, int index, int x, int z) {
    Edge edge = null;
    var n = profile.netherTerrain();
    if (DeepSections.ENABLED && ((x & 15) == 0 || (z & 15) == 0)) {
      // Seven distinct edge samples per aligned 16x16 tile. Neighbouring
      // chunks in an 8x8 window have no hash collisions, even at negative X/Z.
      int point = (x & 15) == 0 ? ((z >> 2) & 3) : 3 + ((x >> 2) & 3);
      int slot = ((x >> 4) & 7) | (((z >> 4) & 7) << 3) | (point << 6);
      edge = profile.borders.get(slot);
      if (edge == null) {
        profile.borders.compareAndSet(slot, null, new Edge());
        edge = profile.borders.get(slot);
      }
      if (edge.load(this, x, z, n, grid, index)) {
        ServerWork.mark(8);
        return;
      }
    }
    densityColumn(grid, index, x, z, -2000, -64, 25);
    if (edge != null && n == profile.netherTerrain()) edge.save(this, x, z, n, grid, index);
  }

  private void densityColumn(
      double[] grid, int index, int x, int z, int low, int high, int stride) {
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
    var vaultShape = profile.refined ? new CavernShape(key, dx, dz, altitude, size) : null;
    double sea = g.enabled ? g.scale(LAVA_SEAS) : 0,
        volume = g.scale(VAULTS),
        volcanic = g.scale(VOLCANISM);
    double basalt = g.enabled ? Relief.smooth((ridge + .6 * link - .44) * 2) : 0;
    double oceanAxis = g.enabled ? Relief.noise(seed + 191, x, z, 115) : 0;
    double tube = g.enabled ? Math.sin(x * .009 + phase) + Math.sin(z * .018 - phase) : 0;
    double chimney = g.enabled ? Relief.chimney(seed, x, z, g) : 0;
    var nether = low <= boundary ? profile.netherTerrain() : null;
    var gallery =
        profile.modern && profile.options.generation() >= 3
            ? FrontierVaults.at(seed, x, z, profile)
            : null;
    if (nether != null) {
      nether.column(grid, index, x, z, g);
      if (profile.modern && profile.integrated && profile.options.generation() >= 5)
        FrontierInferno.shape(grid, index, x, z, seed, boundary, g);
    }
    int start = index;
    for (int y = low; y <= high; y += 4, index += stride) {
      if (nether != null && y <= boundary - 16) continue;
      double portal = nether != null && y <= boundary ? grid[index] : 0;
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
      // Blend the seeded vanilla cavern and paired tunnel fields into the deep
      // rock. Keep faults, connecting shafts and the Nether transition independent.
      if (profile.naturalCaves && y >= caveBottom && y < -68) {
        double a = x / scale, b = y / scale, c = z / scale;
        double chamber = cheese.getValue(a, b * 1.55, c) + .27 * fine - .24 + threshold;
        // Both distances are nonnegative. Each sample tightens the upper
        // bound on the tunnel term, independently of the next sample.
        double ceiling = .108 + threshold * .27;
        if (profile.refined) ceiling += .038 * hall + .019 * fine;
        double shape = chamber;
        if (!DeepSections.ENABLED || chamber <= ceiling) {
          double firstTube = Math.abs(tunnelA.getValue(a, b, c));
          if (!DeepSections.ENABLED || chamber <= ceiling - firstTube)
            shape =
                Math.max(
                    chamber, ceiling - Math.max(firstTube, Math.abs(tunnelB.getValue(a, b, c))));
        }
        double weight = .82 * Relief.smooth(Math.min((-68 - y) / 40., (y - caveBottom) / 48.));
        d = mix(d, shape, weight);
      }
      if (vaultShape != null && y > boundary) {
        d = vaultShape.carve(d, y - center, fine, hall);
        d = Math.max(d, Math.min(vent, 1 - Math.abs(y + 530) / 420.) + .09 * hall);
        if (y < boundary + 96) d += .12 * (boundary + 96 - y) / 96.;
      } else if (y > profile.top()) {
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
      if (gallery != null) d = gallery.carve(d, y, fine, hall);
      if (y >= -76) d -= 1.6 * (y + 76) / 12.;
      if (y <= -1984) d -= (-1984 - y) * .09;
      grid[index] =
          nether != null && y <= boundary
              ? portal + (1 - Relief.smooth((boundary - y) / 16.)) * d
              : d;
    }
    if (profile.modern
        && profile.options.generation() >= 6
        && high >= PlanetDepths.LAKE - 28
        && low <= PlanetDepths.LAKE + 292)
      PlanetDepths.shape(grid, start, x, z, low, high, stride, seed, profile);
  }

  private static final boolean BATCH =
      Boolean.parseBoolean(System.getProperty("terra.batchSections", "true"));
  private final SectionBatch[] pending = new SectionBatch[(-64 - (-2000)) / 16];

  private void set(int x, int y, int z, BlockState b) {
    if (support != null) support.track(x, y, z, b);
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
  // Fully overwritten each pass. Clear on release so imported biome palettes
  // never keep modded objects alive on the worker between worlds.
  private static final ThreadLocal<Palette[]> PALETTES = new ThreadLocal<>();
  private Palette[] underground;

  private static final Palette MARGIN =
      new Palette(DEEPSLATE, TUFF, DEEPSLATE, SHROOMLIGHT, null, null);
  private static final Palette SCORIA =
      new Palette(BLACKSTONE, BASALT, BLACKSTONE, GLOWSTONE, null, null);

  private static Block caveWall(Palette p, double patch) {
    if (p == MARGIN) return patch < 0 ? TUFF : DEEPSLATE;
    if (patch > .04) return DEEPSLATE;
    return patch < -.27 ? p.seam : p.rock;
  }

  private Palette material(int x, int y, int z) {
    if (!profile.continuous
        && y % 4 == 0
        && (profile.hadal ? y == -1836 : (y == -1000 || y == -640 || y == -320)))
      return LAYERS[profile.terrainBand(y)];
    return underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)];
  }

  // Scratch holds no world references and is overwritten completely on every pass.
  private static final ThreadLocal<double[]> GRID =
      ThreadLocal.withInitial(() -> new double[485 * 25]);

  private boolean allowCeilingLight(int y) {
    return !profile.continuous || !profile.integrated || y > profile.top();
  }

  private boolean fill(
      Strata source,
      net.minecraft.world.level.biome.BiomeManager manager,
      net.minecraft.world.level.biome.Climate.Sampler sampler) {
    var margins = source.refined ? new CaveMargins(c, source, sampler, caveBottom) : null;
    var floorPos = new BlockPos.MutableBlockPos();
    var imported = new java.util.HashMap<ResourceKey<Biome>, Palette>();
    for (int y = -2000; y <= -68; y += 4)
      for (int z = 0; z < 16; z += 4)
        for (int x = 0; x < 16; x += 4) {
          var holder = c.getNoiseBiome((x0 + x) >> 2, y >> 2, (z0 + z) >> 2);
          var key = holder.unwrapKey().orElseThrow();
          int layer = profile.continuous ? source.layer(holder) : -1;
          if (layer >= 0 && (layer >= 3) == (profile.integrated && y <= profile.top())) {
            underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)] = LAYERS[layer];
            continue;
          }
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
                              k.location().getNamespace().equals("terra")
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
    if (profile.modern && !profile.refined) {
      for (int k = 1; k < 483; k++)
        for (int i = 0; i < 16; i++) {
          int idx = k * 16 + i;
          int y = k * 4 - 2000;
          long h = hash(seed + 7123, (x0 >> 2) + (i & 3), k, (z0 >> 2) + (i >> 2));
          if (!profile.continuous && (h & 7) < 2)
            underground[idx] = underground[idx + ((h & 8) == 0 ? -16 : 16)];
          if (profile.integrated
              && y > profile.top()
              && y < profile.top() + 88
              && (!profile.continuous
                  || underground[idx] != FROST
                      && underground[idx] != LAYERS[2]
                      && regions.heat((x0 >> 2) + (i & 3), y >> 2, (z0 >> 2) + (i >> 2)) >= .20)) {
            int weight = profile.top() + 88 - y;
            if (profile.continuous
                ? weight
                    > 52 + 36 * Relief.noise(seed + 7123, x0 + (i & 3) * 4, z0 + (i >> 2) * 4, 67)
                : ((h >>> 8) & 127) < weight)
              underground[idx] =
                  profile.continuous ? FISSURE : ((h & 16) == 0 ? FISSURE : LAYERS[3]);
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
          if (profile.continuous && old == LAYERS[2]) continue;
          if (old != LAYERS[0] && old != LAYERS[1] && old != LAYERS[2]) continue;
          underground[slot] =
              switch (reg) {
                case LIMESTONE -> LIME;
                case GRANITE -> GRANITIC;
                case FAULT -> FRACTURE;
                case VOLCANIC ->
                    profile.continuous && regions.heat(wx >> 2, y >> 2, wz >> 2) < .20
                        ? old
                        : FISSURE;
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
    NoiseColumn patches = profile.naturalCaves ? new NoiseColumn(0, 0, 1621) : null;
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
        int fold =
            profile.modern && profile.options.generation() >= 7 && profile.geo.get(BANDS) > 0
                ? SculptedEarth.fold(seed, x0 + x, z0 + z)
                : 0;
        offset += fold;
        int warp = fold == 0 ? 0 : (int) Math.round(fold * profile.geo.scale(BANDS));
        if (profile.geo.enabled) offset = (int) Math.round(offset * profile.geo.scale(BANDS));
        // Continuous 3D patches break up repeated horizontal rings of ice,
        // calcite and basalt. Use the same material in both fill paths.
        if (patches != null) patches.reset((x0 + x) / 17., (z0 + z) / 17., 1621);
        boolean transition = profile.integrated && profile.refined;
        double span =
            transition
                ? (profile.polished ? 82 : 72) + 22 * Relief.noise(seed + 7123, x0 + x, z0 + z, 37)
                : 0;
        // Vary both boundaries of the scoria belt at world scale without
        // changing the Nether's biome sampler, lava level or cave density.
        if (transition && profile.blended)
          span += 18 + 11 * Relief.noise(seed + 7124, x0 + x, z0 + z, 83);
        Palette below = transition ? material(x, profile.top(), z) : null;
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
          Palette bottom = profile.continuous ? cell : material(x, -2000 + 4 * k, z);
          int bottomY = -2000 + 4 * k;
          boolean natural = patches != null && bottomY >= caveBottom;
          double lower = natural ? patches.at((bottomY + warp) / 12.) : 0;
          double upper = natural ? patches.at((bottomY + 3 + warp) / 12.) : 0;
          // Reuse the continuous wall noise in both fill paths. Quiet bands
          // of plain rock separate contrasting floors and their decorations.
          boolean softened = false;
          if (natural && margins != null) {
            double patch = .5 * (lower + upper);
            if (transition && bottomY < caveBottom + span) {
              double heat = Relief.smooth(1 - (bottomY - caveBottom) / span);
              if (profile.polished) {
                // Cross the transition at different heights on neighboring
                // walls. Reach the local Nether rock before the last quart.
                double t = 1 - (bottomY + 1.5 - caveBottom) / span;
                heat = Relief.smooth(t + .12 * (upper - lower));
                patch = Math.clamp(patch, -.48, .48);
              }
              if (profile.blended) {
                double t = 1 - (bottomY + 1.5 - caveBottom) / span;
                heat = Relief.smooth(t + .35 * t * (1 - t) * (upper - lower));
                patch *= 4 * t * (1 - t);
              }
              if (heat > .25 + .40 * patch) {
                bottom = cell = heat > .74 + .32 * patch ? below : SCORIA;
                softened = true;
                natural = profile.polished;
              }
            }
            if (!softened && margins.quiet(x, k, z, patch, profile.polished)) {
              bottom = cell = MARGIN;
              softened = true;
            }
          }
          // In the transition use the same continuous patch noise as the
          // upper caves instead of restarting the repeated Nether bands.
          if (softened && cell != MARGIN && natural) {
            lower = Math.min(-.01, lower - .24);
            upper = Math.min(-.01, upper - .24);
          }
          Block wall = natural ? caveWall(cell, lower) : null;
          if (space == 0 && cell == bottom && top <= 0 && base <= 0 && pending[k >> 2] != null) {
            int lo = -2000 + 4 * k, start = Math.floorMod(lo + offset, 29);
            if ((natural
                    ? caveWall(cell, upper) == wall && Math.abs(lower - upper) < .30
                    : start <= 1 || start >= 5 && start <= 25)
                && pending[k >> 2].solidRun(
                    x,
                    lo,
                    z,
                    (natural ? wall : start < 5 ? cell.seam : cell.rock).defaultBlockState())) {
              if (support != null) support.run(x, lo, z);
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
                if (space == 0 && rng.nextInt(52) == 0 && y < -66 && allowCeilingLight(y))
                  put(x, y + 1, z, palette.light);
                space++;
              }
              continue;
            }
            int seam = Math.floorMod(y + offset, 29);
            double patch = mix(lower, upper, j / 3.);
            Block stone =
                natural ? caveWall(palette, patch) : seam < 5 ? palette.seam : palette.rock;
            if (!softened && space >= 12 && y > profile.top() + 10 && rng.nextInt(18) == 0) {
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
              if (!softened
                  && manager != null
                  && y < -72
                  && (!profile.integrated || Math.abs(y - profile.top()) > 6)) {
                var actual = manager.getBiome(floorPos.set(x0 + x, y, z0 + z));
                if (!actual.equals(c.getNoiseBiome((x0 + x) >> 2, y >> 2, (z0 + z) >> 2))) {
                  int layer = source.layer(actual);
                  var key = actual.unwrapKey().orElseThrow();
                  if (layer >= 0) palette = LAYERS[layer];
                  else if (NETHER.containsKey(key)) palette = NETHER.get(key);
                  else if (imported.containsKey(key)) palette = imported.get(key);
                  else if (key.location().getNamespace().equals("terra"))
                    palette = CAVES.getOrDefault(key.location().getPath(), palette);
                }
              }
              boolean accent =
                  !softened && (!natural || patch < .29 + .12 * sample(x0 + x, y, z0 + z, 1622));
              if (accent) stone = palette.floor;
              if (profile.integrated
                  && profile.modern
                  && profile.options.generation() >= 5
                  && profile.geo.get(VOLCANISM) > 0
                  && y >= NetherTerrain.SEA
                  && y < NetherTerrain.SEA + 8)
                stone = FrontierInferno.shore(seed, x0 + x, z0 + z, stone);
              if (accent
                  && space >= 4
                  && y > profile.top() + 10
                  && (palette == WOOD || palette == MUSHROOM || palette == JEWEL)
                  && ((x * 41 + z * 83 + y * 59) & 127) == 0)
                put(x, y + 1, z, terra.api.Links.bloom.get());
              else if (accent
                  && space >= 5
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
              } else if (accent
                  && space >= 2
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
      if (profile.options.generation() >= 6 && profile.geo.get(INTENSITY) > 0) {
        livingDepths();
        if (profile.integrated && profile.geo.get(VOLCANISM) > 0) {
          undercurrents();
          if (profile.ascension) conduit(sampler);
        }
      }
      if (profile.integrated && profile.geo.get(VOLCANISM) > 0) magma();
    } else waterways();
    if (profile.integrated && !profile.continuous) underworld();
    return profile.integrated && rng.nextInt(40) == 0;
  }

  // An independent noise field keeps neighboring chunks continuous without consuming the
  // upper world's random stream. A solid basalt cap seals the former lava bottom.
  private void abyss() {
    NoiseColumn baseNoise = new NoiseColumn(0, 0, 710);
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int wx = x0 + x, wz = z0 + z;
        baseNoise.reset(wx / 22., wz / 22., 710);
        double tide = baseNoise.face(0);
        baseNoise.reset(wx / 10., wz / 10., 711);
        double ridge = baseNoise.face(0);
        baseNoise.reset(wx / 34., wz / 34., 712);
        double arch = baseNoise.face(0);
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
          } else if (y <= floor + spur)
            block = y == floor + spur ? PEARLESCENT_FROGLIGHT : AMETHYST_BLOCK;
          else if (y >= roof - pendant)
            block = y == roof - pendant ? PEARLESCENT_FROGLIGHT : CRYING_OBSIDIAN;
          else block = AIR;
          if (y >= -2000 || block != AIR) put(x, y, z, block);
        }
      }
  }

  // Use the same density lattice as the cave pass for lateral containment.
  // East and south are already in the grid. Only sample a short extra column
  // for the west and north banks, never load neighbouring chunks.
  private final double[][] fringe = new double[10][];
  private final int[] fringeBottom = new int[10];

  private double node(int x, int y, int z) {
    if (x >= 0 && z >= 0) return GRID.get()[((y + 2000) >> 2) * 25 + z * 5 + x];
    int i = x < 0 ? z : x + 5;
    if (fringe[i] == null || y < fringeBottom[i] || y >= fringeBottom[i] + 32) {
      int low = y - 24;
      if (fringe[i] == null) fringe[i] = new double[8];
      densityColumn(fringe[i], 0, x0 + 4 * x, z0 + 4 * z, low, low + 28, 1);
      fringeBottom[i] = low;
    }
    return fringe[i][(y - fringeBottom[i]) >> 2];
  }

  private double bankDensity(int x, int y, int z) {
    int a = x >> 2, b = z >> 2;
    double u = (x & 3) * .25, w = (z & 3) * .25;
    double d = node(a, y, b);
    if (u > 0) d = mix(d, node(a + 1, y, b), u);
    if (w == 0) return d;
    double e = node(a, y, b + 1);
    if (u > 0) e = mix(e, node(a + 1, y, b + 1), u);
    return mix(d, e, w);
  }

  private boolean bank(int x, int bed, int level, int z) {
    // Vertical interpolation is linear between consecutive nodes.
    for (int y = (level + 3) & ~3; y >= (bed & ~3); y -= 4)
      if (bankDensity(x, y, z) > 0) return false;
    return true;
  }

  private void freshWater(int x, int z, int level, int depth, int clearance, boolean fall) {
    int bed = level - depth;
    // Carve into the original floor. Reject gaps, thin ledges, decorations
    // and suspended shelves instead of placing a liner over empty space.
    for (int y = level; y >= bed - 7; y--) {
      Block b = get(x, y, z);
      if (!b.defaultBlockState().isSolid()
          || b instanceof FallingBlock
          || b == DARK_OAK_LOG
          || b == MUSHROOM_STEM
          || b == RED_MUSHROOM_BLOCK
          || b == AMETHYST_BLOCK) return;
    }
    // Decorations such as a thick dripstone column may be solid too. Check
    // original terrain before allowing either a wet bed or a dry bank.
    if (!bank(x, bed - 7, level, z)) return;
    int toe = profile.blended ? bed - 3 : bed;
    boolean wet =
        depth > 0
            && bank(x - 1, toe, level, z)
            && bank(x + 1, toe, level, z)
            && bank(x, toe, level, z - 1)
            && bank(x, toe, level, z + 1);
    if (!wet) {
      bed = level;
      clearance = Math.min(clearance, 3);
    }
    double sediment = Relief.noise(seed + level, x + x0, z + z0, 11);
    if (profile.refined && wet && sediment < -.32) put(x, bed, z, GRAVEL);
    else if (wet || sediment > -.3) put(x, bed, z, sediment > .35 ? TUFF : CLAY);
    for (int y = bed + 1; y <= level; y++) put(x, y, z, WATER);
    for (int y = 1; y <= clearance; y++) put(x, level + y, z, AIR);
    if (!wet || !fall) return;
    int roof = level + clearance + 1;
    while (roof <= level + 48 && get(x, roof, z) == AIR) roof++;
    if (roof > level + 48 || !anchored(x, roof + 2, z) || !bank(x, roof, roof + 2, z)) return;
    if (profile.polished && support != null) support.fall(x, z, level, roof, WATER);
    put(x, roof - 1, z, WATER);
    for (int y = level + 1; y < roof - 1; y++)
      set(x, y, z, WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
  }

  // Both branches share one bed at confluences. No freestanding spillways.
  private void river(int level, int period, int salt) {
    if (profile.geo.enabled)
      period = (int) Math.round(period / Math.max(.4, profile.geo.scale(RIVERS)));
    double phase = (hash(seed, salt, 0, 0) & 65535) * .0001;
    double crossPhase = (seed & 65535) * .0001;
    for (int x = 0; x < 16; x++) {
      int wx = x + x0;
      double mid = period * .5 + 24 * Math.sin(wx * .024 + phase) + 9 * Math.sin(wx * .051 - phase);
      double lake = Math.max(0, Math.cos(wx * .018 - phase));
      double width = 4 + 17 * lake * lake * lake;
      for (int z = 0; z < 16; z++) {
        int wz = z + z0;
        double axis = Math.floorMod(wz, period) - mid;
        // At high river frequencies a meander can cross the repeat boundary.
        if (profile.refined) axis -= period * Math.rint(axis / period);
        double inset = width - Math.abs(axis);
        if (profile.geo.enabled) {
          double lane = 22 * Math.sin(wz * .017 + crossPhase) + 149;
          inset = Math.max(inset, 5.5 - Math.abs(Math.floorMod(wx, 320) - lane));
        }
        if (profile.refined) {
          if (inset < -22) continue;
          // Warp both branches in world coordinates. Shared banks widen where
          // two branches approach the same supported bed.
          double warp = Relief.noise(seed + salt + 17, wx, wz, 42);
          axis += 12 * warp;
          double main = width - Math.abs(axis - period * Math.rint(axis / period));
          inset = main + 3 * Relief.noise(seed + salt + 18, wx, wz, 64);
          if (profile.geo.enabled) {
            double side =
                5.5
                    - Math.abs(
                        Math.floorMod(wx, 320)
                            - 149
                            - 22 * Math.sin(wz * .017 + crossPhase)
                            + 10 * warp);
            double overlap = Math.max(0, 8 - Math.abs(side - inset));
            inset = Math.max(inset, side) + overlap * overlap / 32;
          }
        }
        if (inset < -5) continue;
        double edge = inset + 2.5 * Relief.noise(seed + salt, wx, wz, 13);
        if (edge < -3) continue;
        if (profile.refined) {
          int depth = edge < 0 ? 0 : 1 + (int) (edge * (.43 + .12 * lake));
          freshWater(
              x,
              z,
              level,
              depth,
              4 + (int) (Math.max(0, edge) * .72),
              depth >= 2 && spring(wx, level, wz));
          continue;
        }
        boolean fall = edge >= 2 && (hash(seed, wx, salt, wz) & 255) == 0;
        freshWater(x, z, level, edge < 0 ? 0 : 1 + (int) (edge * .42), 5 + (int) (edge * .7), fall);
      }
    }
  }

  // At most one candidate per cell, with a four-block inset on each side.
  // freshWater still requires a solid roof, an open shaft and an anchored pool.
  private boolean spring(int x, int level, int z) {
    long site = hash(seed, x >> 4, level, z >> 4);
    return (x & 15) == 4 + (site & 7) && (z & 15) == 4 + ((site >>> 3) & 7);
  }

  private void hydrology() {
    var g = profile.geo;
    double phase = (seed & 65535) * .0001;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        int wx = x + x0, wz = z + z0;
        double basin = Relief.noise(seed + 444, wx, wz, 196),
            fracture = Relief.fault(seed, wx, wz, g);
        if (g.get(SEAS) > 0 && basin > .74 - .31 * g.scale(SEAS))
          pool(x, z, -1030, Math.min(1, (basin - .74 + .31 * g.scale(SEAS)) * 5), false);
        if (g.get(AQUIFERS) > 0) {
          long h = hash(seed, wx >> 7, 1112, wz >> 7);
          double d = Math.hypot((wx & 127) - 64, (wz & 127) - 64);
          if (profile.refined) {
            double dx = (wx & 127) - 56 - ((h >>> 25) & 15);
            double dz = (wz & 127) - 56 - ((h >>> 29) & 15);
            double stretch = 1 + .04 * ((h >>> 33) & 15);
            d =
                Math.hypot(dx, dz * stretch)
                    + 7 * Relief.noise(seed + 1113, wx, wz, 23)
                    + 3 * Relief.noise(seed + 1114, wx, wz, 9);
          }
          if (d < 43 && ((h >>> 17) & 255) < 105 * g.scale(AQUIFERS))
            pool(x, z, -437 - (int) (h & 63), 1 - Math.max(0, d) / 43, false);
        }
        if (fracture > .48 && g.get(VOLCANISM) > 0)
          pool(x, z, profile.integrated ? profile.top() + 137 : -1510, fracture - .48, true);
        if (!profile.continuous && profile.integrated && g.get(LAVA_SEAS) > 0) {
          double axis = Math.abs(Math.sin(.009 * wx + phase) + Math.sin(.018 * wz - phase));
          if (axis < .14 * g.scale(LAVA_SEAS))
            pool(x, z, -1920, 1 - axis / (.14 * g.scale(LAVA_SEAS)), true);
        }
      }
  }

  // Only embed hot reservoirs into existing rock. A thin lining suspended in a
  // cavern is not a foundation. Do not span a gap with an artificial pillar.
  private boolean anchored(int x, int y, int z) {
    for (int j = 0; j < 3; j++) {
      Block b = get(x, y - j, z);
      if (!b.defaultBlockState().isSolid() || b instanceof FallingBlock) return false;
    }
    return true;
  }

  // Require intact rock below the lining and on all four sides of a new
  // hot pool. Sample the same global lattice as water, including chunk edges.
  private boolean hotBanks(int x, int bed, int level, int z) {
    return !profile.blended
        || (bank(x, bed - 3, bed, z)
            && bank(x - 1, bed, level, z)
            && bank(x + 1, bed, level, z)
            && bank(x, bed, level, z - 1)
            && bank(x, bed, level, z + 1));
  }

  private void pool(int x, int z, int level, double depth, boolean lava) {
    int bed = level - (int) Math.round(depth * (lava ? 6 : 19));
    if (!lava) {
      freshWater(
          x,
          z,
          level,
          level - bed,
          3 + (int) (depth * 32),
          profile.refined && depth > .24 && spring(x + x0, level, z + z0));
      return;
    }
    if (profile.continuous
        && (regions.heat((x0 + x) >> 2, level >> 2, (z0 + z) >> 2) < .10
            || !anchored(x, bed - 5, z))) return;
    if (!hotBanks(x, bed, level, z)) return;
    for (int y = bed - 4; y <= bed; y++) put(x, y, z, BLACKSTONE);
    for (int y = bed + 1; y <= level; y++) put(x, y, z, LAVA);
    for (int y = 1; y < 3 + depth * 9; y++) put(x, level + y, z, AIR);
  }

  // Finish a chamber after all section batches are installed, before carvers and ores.
  private void livingDepths() {
    long key = hash(seed, x0 >> 9, 607, z0 >> 9);
    int a = (x0 & 511) - 256, b = (z0 & 511) - 256;
    if (Math.abs(a + 8) > 110 || Math.abs(b + 8) > 110 || !PlanetDepths.active(key, profile))
      return;
    int theme = (int) ((key >>> 13) % 3);
    int level = PlanetDepths.LAKE;
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int u = a + x, v = b + z;
        if (Math.abs(u) > 95 || Math.abs(v) > 95) continue;
        double h = PlanetDepths.chamber(seed, x0 + x, z0 + z, profile);
        if (h < .26 || Math.hypot(Math.abs(u) - 43, Math.abs(v) - 43) < 13) continue;
        double radius =
            Math.hypot(u, v)
                + 7 * Relief.noise(key, u, v, 16)
                + 4 * Relief.noise(key + 28, u, v, 7);
        if (theme == 0 && profile.geo.get(SEAS) > 0 && radius < 48) {
          // Back the bowl with the solid layer in the density field. Neither the
          // water nor the rim uses a neighbouring chunk's generation state.
          int bed = level + (int) Math.floor((radius - 34) / 4.);
          bed = Math.max(level - 7, bed);
          for (int y = level - 9; y <= bed; y++)
            put(
                x,
                y,
                z,
                y == bed ? (radius < 33 ? CLAY : radius > 40 ? MOSS_BLOCK : GRAVEL) : TUFF);
          for (int y = bed + 1; y <= level; y++) put(x, y, z, WATER);
          if (bed <= level
              && u >= -2
              && u <= 2
              && v >= 18
              && v <= 20
              && profile.options.rivers()
              && profile.geo.get(RIVERS) > 0) {
            int roof = level + 1;
            while (roof < level + 185 && get(x, roof, z) == AIR) roof++;
            if (roof >= level + 12
                && roof < level + 185
                && get(x, roof, z).defaultBlockState().isSolid())
              for (int y = level + 1; y < roof; y++)
                set(x, y, z, WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
          }
          continue;
        }
        if (h < .33) continue;
        int floor = level + 8;
        while (floor > level - 11 && get(x, floor, z) == AIR) floor--;
        if (floor >= level + 8
            || floor <= level - 11
            || !get(x, floor, z).defaultBlockState().isSolid()) continue;
        boolean trees = theme == 1;
        double stone = Relief.noise(key + 401, u, v, 14);
        put(x, floor, z, trees ? MOSS_BLOCK : theme == 2 && stone > -.21 ? CALCITE : TUFF);
        int spacing = trees ? 13 : 18;
        long cluster = hash(key, Math.floorDiv(u, spacing), 638, Math.floorDiv(v, spacing));
        int dx = Math.floorMod(u, spacing) - 5 - (int) (cluster & 3);
        int dz = Math.floorMod(v, spacing) - 5 - (int) ((cluster >>> 2) & 3);
        int r = dx * dx + dz * dz;
        if (trees
            && r <= 12
            && Math.hypot(u - dx, v - dz) < 42
            && Math.hypot(Math.abs(u - dx) - 43, Math.abs(v - dz) - 43) > 18) {
          int height = 6 + (int) ((cluster >>> 9) & 7);

          // Use a common crown elevation across the cell, including across chunk borders.
          int crown = level - 6 + height;
          if (r == 0) for (int y = floor + 1; y < crown; y++) put(x, y, z, DARK_OAK_LOG);
          for (int y = crown - 1; y <= crown + (r <= 5 ? 2 : 0); y++)
            if (r == 0 && y == crown) put(x, y, z, SHROOMLIGHT);
            else if (get(x, y, z) == AIR)
              set(
                  x,
                  y,
                  z,
                  AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        } else if (theme == 2 && r <= 15 && (cluster & 31) != 0) {
          int diameter = 5 + (int) ((cluster >>> 19) & 7);
          if (r > diameter) continue;
          int height = 3 + (int) ((cluster >>> 8) & 31) + (diameter - r);
          if ((cluster & 32) != 0) height = Math.max(1, height / 2);
          int tip = (int) ((cluster >>> 33) & 3);
          for (int t = 1; t <= height && get(x, floor + t, z) == AIR; t++)
            put(
                x,
                floor + t,
                z,
                t == height && r <= tip
                    ? PEARLESCENT_FROGLIGHT
                    : t < 4
                        ? CALCITE
                        : t * 4 < height && stone < .13 ? PURPLE_TERRACOTTA : AMETHYST_BLOCK);
        }
      }
  }

  // Material changes occur only on exposed Nether floors. Preserve the native
  // biome where the lava shoreline gives way to cool rock.
  private void undercurrents() {
    int ceiling = profile.top();
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int wx = x0 + x, wz = z0 + z;
        if (get(x, NetherTerrain.SEA, z) != LAVA) continue;
        double heat = Relief.noise(seed + 919, wx, wz, 73);
        if (heat < .10) continue;
        double field = Relief.noise(seed + 526, wx >> 2, wz >> 2, 1);
        if (heat > .29 && field > .08) {
          int base = NetherTerrain.SEA;
          while (base > NetherTerrain.SEA - 36 && get(x, base, z) == LAVA) base--;
          if (!get(x, base, z).defaultBlockState().isSolid()) continue;
          int crest = NetherTerrain.SEA + 1 + (int) (field * heat * 32);
          for (int y = base + 1; y <= crest; y++) {
            if (get(x, y, z) != LAVA && get(x, y, z) != AIR) break;
            put(x, y, z, y == crest && field > .64 ? OBSIDIAN : field > .45 ? BASALT : BLACKSTONE);
          }
        } else if ((hash(seed, wx >> 2, 601, wz >> 2) & 127) == 0
            && profile.geo.get(LAVA_SEAS) > 0) {
          int roof = NetherTerrain.SEA + 1;
          while (roof < ceiling - 20 && get(x, roof, z) == AIR) roof++;
          if (roof > NetherTerrain.SEA + 36
              && roof < ceiling - 20
              && get(x, roof, z).defaultBlockState().isSolid()) {
            put(x, roof, z, MAGMA_BLOCK);
            for (int y = NetherTerrain.SEA + 1; y < roof; y++)
              set(x, y, z, LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
          }
        }
      }
  }

  private void conduit(net.minecraft.world.level.biome.Climate.Sampler climate) {
    if (profile.mountains.settings == null) return;
    long center = profile.mountains.volcano(climate, x0 + 8, z0 + 8);
    if (center == Long.MIN_VALUE) return;
    int u = x0 - (int) (center >> 32), v = z0 - (int) center;
    if (Math.abs(u + 8) > 40 || Math.abs(v + 8) > 40) return;
    // Keep the upper 64 blocks sealed. A tube opens into the hot zone below.
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        int dx = u + x, dz = v + z;
        if (dx * dx + dz * dz > 400) continue;
        for (int y = profile.top() - 16; y <= -72; y++) {
          double ax = dx + 8 * Math.sin(y * .026), az = dz + 8 * Math.cos(y * .026);
          double d = ax * ax + az * az;
          if (d < 20 && y < -96) put(x, y, z, y < profile.top() + 22 ? LAVA : AIR);
          else if (d < 72)
            put(x, y, z, d < 33 && (y & 15) < 4 ? MAGMA_BLOCK : d < 52 ? BASALT : BLACKSTONE);
          else if (d < 135 && get(x, y, z) != AIR && get(x, y, z) != WATER && (y & 31) < 8)
            put(x, y, z, TUFF);
        }
      }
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
        if (profile.refined && ((h >>> (48 + (dx < 0 ? 1 : 0) + (dz < 0 ? 2 : 0))) & 1) == 0)
          continue;
        int y = center - 20;
        while (y > center - 210 && get(x, y, z) == AIR) y--;
        if (y <= center - 210 || !get(x, y, z).defaultBlockState().isSolid()) continue;
        int height = 6 + (int) ((h >>> 23) & 15) + (25 - radius) * 4 / 5;
        for (int n = 1; n <= height && get(x, y + n, z) == AIR; n++)
          put(x, y + n, z, n == height || n % 11 == 0 ? PEARLESCENT_FROGLIGHT : AMETHYST_BLOCK);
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
        if (profile.continuous
            && (regions.heat(wx >> 2, level >> 2, wz >> 2) < .10 || !anchored(x, level - 6, z)))
          continue;
        if (!hotBanks(x, level - 3, level, z)) continue;
        for (int y = level - 5; y <= level; y++)
          put(
              x,
              y,
              z,
              r < 1 && y > level - 3 ? LAVA : y == level && r < 1.2 ? MAGMA_BLOCK : BLACKSTONE);
        if (profile.continuous) {
          // A waterfall must start at a natural ceiling, even in a tall chamber.
          int limit = roof + 24;
          while (roof < limit && !anchored(x, roof + 5, z)) roof++;
          if (regions.heat(wx >> 2, roof >> 2, wz >> 2) < .05) roof = limit;
          if (roof == limit) {
            for (int y = level + 1; y <= level + 3; y++) put(x, y, z, AIR);
            continue;
          }
        }
        for (int y = level + 1; y < roof; y++) put(x, y, z, AIR);
        for (int y = roof; y < roof + 3; y++) put(x, y, z, BASALT);
        if (dx == 0 && dz == 0) {
          if (profile.polished && support != null) support.fall(x, z, level, roof, LAVA);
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
          boolean fall = Math.floorMod(wx, 100) == 0 && Math.floorMod(wz, 192) == Math.round(mid);
          freshWater(x, z, y, Math.max(0, depth + 1), 6 + (int) (width - dist), fall);
        }
        long key = hash(seed, Math.floorDiv(wx, 96), 951, Math.floorDiv(wz, 96));
        double dx = Math.floorMod(wx, 96) - 36 - (key & 15),
            dz = Math.floorMod(wz, 96) - 36 - ((key >>> 4) & 15);
        double r = dx * dx / 400 + dz * dz / 121;
        if (r < 1.6) {
          int y = profile.top() + 66 - (int) ((key >>> 12) & 31);
          if (profile.continuous
              && (regions.heat(wx >> 2, y >> 2, wz >> 2) < .10 || !anchored(x, y - 4, z))) continue;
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

  // Explicit JSON rules retain their authored bounds and attempt counts. Only
  // tag-only imports lacking a compatible placed feature use the scaled fallback.
  private void extraVeins(java.util.List<OreBridge.Rule> rules) {
    for (var rule : rules) {
      if (!profile.integrated && rule.high() <= -1000) continue;
      int low = Math.max(profile.height(rule.low()), c.getMinBuildHeight() + 6);
      int high = profile.height(rule.high());
      double attempts = rule.attempts() * profile.geo.scale(ORES);
      if (rule.automatic()) {
        low = rule.autoCave() ? caveBottom : c.getMinBuildHeight() + 6;
        high = rule.autoCave() ? -65 : profile.top();
        attempts *= (high - low + 1) / 128.;
      }
      if (low > high) continue;
      for (; attempts > 0; attempts--) {
        if (attempts < 1 && rng.nextDouble() >= attempts) break;
        int y = rng.nextInt(low, high + 1);
        var ore = rule.blocks().get(rng.nextInt(rule.blocks().size()));
        vein(y, ore, rule.size(), low, high);
      }
    }
  }

  private void vein(int y, Block ore, int size, int low, int high) {
    int x = rng.nextInt(2, 14), z = rng.nextInt(2, 14), b = profile.bandAt(y);
    for (int i = 0; i < size; i++) {
      Block t = get(x, y, z);
      Palette m = y < -1994 ? LAYERS[5] : material(x, y, z);
      if (t == m.rock || t == m.seam || (profile.naturalCaves && y >= caveBottom && t == DEEPSLATE))
        put(x, y, z, ore);
      int axis = rng.nextInt(3), delta = rng.nextBoolean() ? 1 : -1;
      if (axis == 0) x = Math.clamp(x + delta, 0, 15);
      if (axis == 1) z = Math.clamp(z + delta, 0, 15);
      if (axis == 2 && y + delta >= low && y + delta <= high && profile.bandAt(y + delta) == b)
        y += delta;
    }
  }

  // A small nether-brick keep with wart beds and an active blaze cage.
  private void outpost(int y) {
    for (int x = 1; x <= 14; x++)
      for (int z = 1; z <= 14; z++) {
        for (int h = 1;
            h <= 3
                && OutpostSite.clear(
                    c.getSection(c.getSectionIndex(y - h)).getBlockState(x, (y - h) & 15, z));
            h++) put(x, y - h, z, NETHER_BRICKS);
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
