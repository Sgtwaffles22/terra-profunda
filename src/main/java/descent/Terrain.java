package descent;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.Map;
import java.util.SplittableRandom;
import net.minecraft.core.BlockPos;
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
  private final int x0, z0;
  private final long seed;
  private final ChunkAccess c;
  private final SplittableRandom rng;

  private Terrain(ChunkAccess c, long seed) {
    this.c = c;
    this.seed = seed;
    x0 = c.getPos().getMinBlockX();
    z0 = c.getPos().getMinBlockZ();
    rng = new SplittableRandom(hash(seed, x0, 0, z0));
  }

  public static void build(
      ChunkAccess c, long seed, StructureManager structures, RegistryAccess access, Strata source) {
    var terrain = new Terrain(c, seed);
    terrain.fill(source);
    if (!structures.shouldGenerateStructures() || !c.hasAnyStructureReferences()) return;
    var registry = access.registryOrThrow(Registries.STRUCTURE);
    var fortress = registry.get(BuiltinStructures.FORTRESS);
    var bastion = registry.get(BuiltinStructures.BASTION_REMNANT);
    for (var start :
        structures.startsForStructure(
            c.getPos(), s -> s == fortress || s == bastion || StructureBridge.carves(source, s))) {
      for (var piece : start.getPieces())
        terrain.openCavern(
            piece.getBoundingBox(),
            start.getStructure() == fortress,
            start.getStructure() != fortress && start.getStructure() != bastion);
    }
  }

  // Carve only the local chunk, while the deep geology is still being generated.
  // Leave a floor for the bastion. Fortress bridges can extend their piers downward.
  private void openCavern(BoundingBox box, boolean bridge, boolean support) {
    if (box.maxY() >= -1000 || box.minY() <= -1952) return;
    int reach = bridge ? 8 : 6;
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
        int low = Math.max(-1951, box.minY() - (bridge ? (int) margin : 0));
        int high = Math.min(-1001, box.maxY() + (int) (margin * 1.5));
        int localX = x - x0, localZ = z - z0;
        if (support && dx == 0 && dz == 0) {
          // A shallow shelf supports template floors suspended over an open cave.
          for (int y = low - 1; y >= Math.max(low - 3, -1951) && get(localX, y, localZ) == AIR; y--)
            put(localX, y, localZ, NETHERRACK);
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
    var big = new NoiseColumn(x / 42., z / 42., 21);
    var detail = new NoiseColumn(x / 13., z / 13., 327);
    var first = new NoiseColumn(x / 25., z / 25., 338);
    var second = new NoiseColumn(x / 24., z / 24., 199);
    var halls = new NoiseColumn(x / 65., z / 65., 521);
    for (int y = -2000; y <= -64; y += 4, index += 25) {
      double shaft = Math.abs(first.at(y / 64.)) + Math.abs(second.at(y / 57.));
      double hall = Math.cos(y * .116 + halls.at(y / 125.) * 2.7);
      double d = big.at(y / 21.) + .43 * detail.at(y / 9.) + .34 * hall - (y <= -1000 ? .15 : .29);
      d = Math.max(d, .25 - shaft);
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
      pending[index].install(c.getSections(), index);
      pending[index] = null;
    }
    c.getSection(index).setBlockState(x, y & 15, z, b, false);
  }

  private void put(int x, int y, int z, Block b) {
    set(x, y, z, b.defaultBlockState());
  }

  private Block get(int x, int y, int z) {
    return c.getSection((y + 2000) >> 4).getBlockState(x, y & 15, z).getBlock();
  }

  private static double plane(double[] grid, int p, double u, double w) {
    return mix(mix(grid[p], grid[p + 1], u), mix(grid[p + 5], grid[p + 6], u), w);
  }

  // Cache the actual saved biome per 4x4x4 cell, avoiding a registry lookup per block.
  private final Palette[] underground = new Palette[16 * 250];

  private Palette material(int x, int y, int z) {
    if (y >= -1000) return LAYERS[Strata.band(y)];
    return underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)];
  }

  private void fill(Strata source) {
    var imported = new java.util.HashMap<ResourceKey<Biome>, Palette>();
    for (int y = -2000; y <= -1004; y += 4)
      for (int z = 0; z < 16; z += 4)
        for (int x = 0; x < 16; x += 4) {
          var holder = c.getNoiseBiome((x0 + x) >> 2, y >> 2, (z0 + z) >> 2);
          var key = holder.unwrapKey().orElseThrow();
          Block floor = source.floor(key);
          underground[((y + 2000) >> 2) * 16 + (z >> 2) * 4 + (x >> 2)] =
              floor == null
                  ? NETHER.getOrDefault(key, LAYERS[Strata.band(y)])
                  : imported.computeIfAbsent(
                      key, k -> new Palette(NETHERRACK, BLACKSTONE, floor, GLOWSTONE, null, null));
        }
    // Preserve existing modded terrain, specialized sections and the fluid layer.
    for (int i = 4; BATCH && i < pending.length; i++) {
      var section = c.getSection(i);
      if (section.getClass() == LevelChunkSection.class
          && section.getStates().getClass() == PalettedContainer.class
          && section.hasOnlyAir()
          && !section.maybeHas(s -> s != AIR.defaultBlockState())) {
        pending[i] = new SectionBatch();
      }
    }
    double[] grid = new double[485 * 25];
    for (int w = 0; w <= 4; w++)
      for (int u = 0; u <= 4; u++) densityColumn(grid, w * 5 + u, x0 + u * 4, z0 + w * 4);
    for (int z = 0; z < 16; z++)
      for (int x = 0; x < 16; x++) {
        for (int y = -64; y < -58; y++) if (get(x, y, z) == BEDROCK) put(x, y, z, DEEPSLATE);
        double u = (x & 3) * .25, w = (z & 3) * .25;
        int p = (z >> 2) * 5 + (x >> 2), space = 0;
        int offset = ((x0 + x) >> 3) + ((z0 + z) >> 3);
        double top = plane(grid, 484 * 25 + p, u, w);
        for (int k = 483; k >= 0; k--) {
          double base = plane(grid, k * 25 + p, u, w);
          Palette cell = material(x, -1997 + 4 * k, z);
          Palette bottom = material(x, -2000 + 4 * k, z);
          for (int j = 3; j >= 0; j--) {
            int y = -2000 + 4 * k + j;
            // The exact boundary block belongs to the lower band.
            Palette palette = j == 0 ? bottom : cell;
            if (y == -2000 || (y <= -1997 && rng.nextInt(4) > y + 1999)) {
              put(x, y, z, BEDROCK);
              continue;
            }
            if (mix(base, top, j * .25) > 0) {
              if (y <= -1952) {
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
            if (space > 0) {
              stone = palette.floor;
              if (space >= 5
                  && palette.spire != null
                  && rng.nextInt(palette.floor == BASALT ? 9 : 34) == 0) {
                int h = rng.nextInt(2, Math.min(space, 9));
                for (int t = 1; t <= h; t++) put(x, y + t, z, palette.spire);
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
      if (pending[i] != null) pending[i].install(c.getSections(), i);
      pending[i] = null;
    }
    for (int i = 0; i < 88; i++) {
      int y = rng.nextInt(-1994, -76);
      vein(y, Descent.ore(Strata.band(y)), rng.nextInt(3, 7));
    }
    for (int i = 0; i < 55; i++)
      vein(
          rng.nextInt(-994, -78),
          switch (rng.nextInt(10)) {
            case 0 -> DEEPSLATE_DIAMOND_ORE;
            case 1, 2 -> DEEPSLATE_GOLD_ORE;
            case 3, 4 -> DEEPSLATE_REDSTONE_ORE;
            default -> DEEPSLATE_IRON_ORE;
          },
          5);
    for (int i = 0; i < 65; i++)
      vein(rng.nextInt(-1980, -1006), rng.nextBoolean() ? NETHER_GOLD_ORE : NETHER_QUARTZ_ORE, 7);
    for (int i = 0; i < 3; i++) vein(rng.nextInt(-1960, -1680), ANCIENT_DEBRIS, 2);
    boolean keep = rng.nextInt(40) == 0;
    for (var rule : OreBridge.rules) {
      for (int i = 0; i < rule.attempts(); i++) {
        int y = rng.nextInt(rule.low(), rule.high() + 1);
        var ore = rule.blocks().get(rng.nextInt(rule.blocks().size()));
        vein(y, ore, rule.size(), rule.low(), rule.high());
      }
    }
    if (keep) outpost();
  }

  private void vein(int y, Block ore, int size) {
    vein(y, ore, size, -1995, -65);
  }

  private void vein(int y, Block ore, int size, int low, int high) {
    int x = rng.nextInt(2, 14), z = rng.nextInt(2, 14), b = Strata.band(y);
    for (int i = 0; i < size; i++) {
      Block t = get(x, y, z);
      Palette m = material(x, y, z);
      if (t == m.rock || t == m.seam) put(x, y, z, ore);
      int axis = rng.nextInt(3), delta = rng.nextBoolean() ? 1 : -1;
      if (axis == 0) x = Math.clamp(x + delta, 0, 15);
      if (axis == 1) z = Math.clamp(z + delta, 0, 15);
      if (axis == 2 && y + delta >= low && y + delta <= high && Strata.band(y + delta) == b)
        y += delta;
    }
  }

  // A small nether-brick keep with wart beds and an active blaze cage.
  private void outpost() {
    int y = -1110;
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
