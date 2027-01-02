package terra;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Daylight a small, dry portion of an existing fault. Never cut the lower cave network. */
public final class SurfaceOpenings {
  private SurfaceOpenings() {}

  private static final int JOIN = -76;
  private static final int[] ODDS = {0, 20, 65, 100};

  /**
   * One owner per eight-chunk tile. The one-chunk margin puts the whole footprint inside that tile
   * and inside the owner's vanilla feature write radius.
   */
  public record Site(int x, int z, boolean sinkhole, long salt) {
    public ChunkPos owner() {
      return new ChunkPos(x >> 4, z >> 4);
    }
  }

  /** Generation-only marker on the owner protochunk, never stored in the world. */
  public interface Owner {
    Passage terra$passage();

    void terra$passage(Passage value);
  }

  public record Passage(int x, int z, int top) {
    public boolean contains(BlockPos pos) {
      return pos.getY() >= JOIN - 12
          && pos.getY() <= top
          && pos.getX() >= x
          && pos.getX() <= x + 1
          && pos.getZ() >= z
          && pos.getZ() <= z + 1;
    }
  }

  // Geodes can replace air after the cut. Only one owner can occur in a 3x3
  // feature area because the 8-chunk selection tiles have margins on both sides.
  public static Passage nearby(WorldGenRegion region) {
    var center = region.getCenter();
    for (int dz = -1; dz <= 1; dz++)
      for (int dx = -1; dx <= 1; dx++) {
        int x = center.x + dx, z = center.z + dz;
        if ((x & 7) == 0 || (x & 7) == 7 || (z & 7) == 0 || (z & 7) == 7) continue;
        var c = region.getChunk(x, z, ChunkStatus.CARVERS, false);
        if (c instanceof Owner owner && owner.terra$passage() != null)
          return owner.terra$passage();
      }
    return null;
  }

  public static boolean enabled(Strata s) {
    return s.hadal
        && s.modern
        && s.naturalCaves
        && s.geo.enabled
        && s.options.openings() > 0
        && s.geo.get(Geology.Field.FAULTS) > 0;
  }

  private static boolean selected(long key, int mode) {
    return mode > 0 && mode < ODDS.length && (key >>> 32) % 100 < ODDS[mode];
  }

  // Choose a four-block lattice point shared by both the fault field and the terrain
  // interpolator. A denser setting keeps all the same candidate locations.
  public static Site site(long seed, int tileX, int tileZ, Geology g, int mode) {
    long key = Terrain.hash(seed, tileX, 2107, tileZ);
    if (!g.enabled || !selected(key, mode) || g.get(Geology.Field.FAULTS) == 0) return null;
    for (int j = 0; j < 36; j++) {
      int n = (int) (((key >>> 8) & 65535) + j * 17) % 36;
      int cx = tileX * 8 + 1 + n % 6, cz = tileZ * 8 + 1 + n / 6;
      int sx = 0, sz = 0;
      double best = .935;
      for (int dz = 4; dz <= 12; dz += 4)
        for (int dx = 4; dx <= 12; dx += 4) {
          int x = 16 * cx + dx, z = 16 * cz + dz;
          double f = Relief.fault(seed, x, z, g);
          if (f > best) {
            sx = x;
            sz = z;
            best = f;
          }
        }
      if (best > .935) return new Site(sx, sz, (key & 3) == 0, key);
    }
    return null;
  }

  // Most chunks exit after one hash or a few cheap samples. No registry or live
  // world accesses in the placement pattern, and no shared mutable random source.
  private static Site candidate(long seed, ChunkPos pos, Strata source) {
    int dx = pos.x & 7, dz = pos.z & 7;
    if (dx == 0 || dx == 7 || dz == 0 || dz == 7) return null;
    int tx = pos.x >> 3, tz = pos.z >> 3, mode = source.options.openings();
    if (!selected(Terrain.hash(seed, tx, 2107, tz), mode)) return null;
    for (int z = 4; z <= 12; z += 4)
      for (int x = 4; x <= 12; x += 4) {
        if (Relief.fault(seed, pos.getMinBlockX() + x, pos.getMinBlockZ() + z, source.geo) > .935) {
          var s = site(seed, tx, tz, source.geo, mode);
          return s != null && pos.equals(s.owner()) ? s : null;
        }
      }
    return null;
  }

  public static boolean protectedSpawn(Site site, BlockPos spawn) {
    long dx = (long) site.x - spawn.getX(), dz = (long) site.z - spawn.getZ();
    return dx * dx + dz * dz < 192L * 192;
  }

  public static void place(
      WorldGenRegion region, ChunkAccess chunk, StructureManager structures, Strata source) {
    if (!enabled(source)
        || !Depth.supported(chunk.getMinBuildHeight())
        || region instanceof DistantWork.Region
        || region.getLevel().dimension() != Level.OVERWORLD) return;
    long seed = region.getSeed();
    Site s = candidate(seed, chunk.getPos(), source);
    if (s == null
        || protectedSpawn(s, BlockPos.ZERO)
        || protectedSpawn(s, region.getLevel().getLevelData().getSpawnPos())) return;
    new Cut(
            s,
            seed,
            source.geo,
            source.options.generation() >= 6 && source.geo.get(Geology.Field.VERTICAL) > 0)
        .apply(region, structures);
  }

  // The normal to the fault contour determines the direction of the opening.
  // Bend the axis back towards the contour and feather both ends into shallow ledges.
  private static final class Cut {
    final Site site;
    final long seed;
    final Geology geology;
    final int x0, z0;
    final ChunkAccess[] chunks = new ChunkAccess[9];
    final int[] top = new int[48 * 48], bottom = new int[48 * 48];
    final double[] profile = new double[48 * 48];
    final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    int minX = 48, minZ = 48, maxX = -1, maxZ = -1;

    final boolean skylight;

    Cut(Site s, long seed, Geology geology, boolean skylight) {
      this.skylight = skylight;
      this.site = s;
      this.seed = seed;
      this.geology = geology;
      x0 = (s.x & ~15) - 16;
      z0 = (s.z & ~15) - 16;
    }

    void outline() {
      int x = site.x, z = site.z;
      double gx = (Relief.faultLine(seed, x + 5, z) - Relief.faultLine(seed, x - 5, z)) * .1;
      double gz = (Relief.faultLine(seed, x, z + 5) - Relief.faultLine(seed, x, z - 5)) * .1;
      double gradient = Math.hypot(gx, gz);
      double nx = gradient < 1e-7 ? 1 : gx / gradient, nz = gradient < 1e-7 ? 0 : gz / gradient;
      double center = Relief.faultLine(seed, x, z);
      boolean wide = site.sinkhole;
      double length = wide ? 8 + ((site.salt >>> 5) & 3) : 16 + ((site.salt >>> 5) & 3);
      double width =
          wide
              ? length * (.67 + ((site.salt >>> 9) & 3) * .06)
              : 2.5 + ((site.salt >>> 9) & 3) * .34;
      // Feather the tips inside the owner's writable radius.
      for (int j = 2; j < 46; j++)
        for (int i = 2; i < 46; i++) {
          int wx = x0 + i, wz = z0 + j, dx = wx - x, dz = wz - z;
          double u = dz * nx - dx * nz, v = dx * nx + dz * nz;
          if (Math.abs(u) > length + 1 || Math.abs(v) > width + 4) continue;
          double along = u / length;
          double line =
              Relief.faultLine(seed, (int) Math.round(x - u * nz), (int) Math.round(z + u * nx));
          double turn = Math.clamp((line - center) / Math.max(.001, gradient), -2.25, 2.25);
          double across =
              (v + turn * (wide ? .38 : .8) + .72 * Relief.noise(seed + 414, wx, wz, 6)) / width;
          double depth =
              1 - along * along - across * across + .16 * Relief.noise(seed + 415, wx, wz, 4);
          depth *= Math.min(1, Math.min(Math.min(i, 47 - i), Math.min(j, 47 - j)) / 4.);
          if (depth <= .055) continue;
          profile[i + j * 48] = depth;
          minX = Math.min(minX, i);
          minZ = Math.min(minZ, j);
          maxX = Math.max(maxX, i);
          maxZ = Math.max(maxZ, j);
        }
    }

    ChunkAccess part(int x, int z) {
      return chunks[(x >> 4) + 3 * (z >> 4)];
    }

    BlockState read(int x, int y, int z) {
      var c = part(x, z);
      return c.getSection(c.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15);
    }

    private final List<BoundingBox> reserves = new ArrayList<>();

    private boolean prepare(WorldGenRegion region, StructureManager structures) {
      var box =
          new BoundingBox(
              x0 + minX - 7,
              skylight ? -240 : JOIN - 8,
              z0 + minZ - 7,
              x0 + maxX + 7,
              region.getMaxBuildHeight() - 1,
              z0 + maxZ + 7);
      for (int z = 0; z < 3; z++)
        for (int x = 0; x < 3; x++) {
          int cx = (x0 >> 4) + x, cz = (z0 >> 4) + z;
          var c = region.getChunk(cx, cz, ChunkStatus.CARVERS, false);
          if (!(c instanceof ProtoChunk)
              || c instanceof ImposterProtoChunk
              || c.getPersistedStatus().isOrAfter(ChunkStatus.FULL)) return false;
          chunks[x + z * 3] = c;
          if (!structures.shouldGenerateStructures() || !c.hasAnyStructureReferences()) continue;
          for (var set : c.getAllReferences().values()) {
            var it = set.iterator();
            while (it.hasNext()) {
              var start = new ChunkPos(it.nextLong());
              if (site.owner().getChessboardDistance(start) > 8) return false;
            }
          }
          for (var start : structures.startsForStructure(c.getPos(), s -> true)) {
            if (!start.getBoundingBox().intersects(box)) continue;
            for (var piece : start.getPieces()) {
              var bounds = piece.getBoundingBox();
              if (bounds.intersects(box) && !reserves.contains(bounds)) reserves.add(bounds);
            }
          }
        }
      return true;
    }

    // Check the actual tapered excavation. A mineshaft under the uncut
    // corner of the bounding rectangle does not touch the fault.
    boolean reserved(int x, int z, int floor) {
      for (var box : reserves) {
        int pad = box.maxY() >= 48 ? 7 : 4;
        if (floor <= box.maxY() + pad
            && x >= box.minX() - pad
            && x <= box.maxX() + pad
            && z >= box.minZ() - pad
            && z <= box.maxZ() + pad) return true;
      }
      return false;
    }

    static boolean natural(BlockState b) {
      if (b.hasBlockEntity()
          || !b.getFluidState().isEmpty()
          || b.is(BlockTags.ICE)
          || b.is(BlockTags.LOGS)) return false;
      return b.isAir()
          || b.is(BlockTags.OVERWORLD_CARVER_REPLACEABLES)
          || b.is(BlockTags.BASE_STONE_OVERWORLD)
          || b.is(BlockTags.DIRT)
          || b.is(BlockTags.TERRACOTTA)
          || b.is(BlockTags.FLOWERS)
          || b.is(SHORT_GRASS)
          || b.is(TALL_GRASS)
          || b.is(FERN)
          || b.is(LARGE_FERN)
          || b.is(SNOW)
          || b.is(SNOW_BLOCK)
          || b.is(CALCITE)
          || b.is(DRIPSTONE_BLOCK)
          || b.is(POINTED_DRIPSTONE)
          || b.is(net.neoforged.neoforge.common.Tags.Blocks.ORES);
    }

    // A neighbor may already have planted a tree. Keep a continuous bank from the
    // trunk to the outer rim instead of leaving it on a thin pillar or removing it.
    private boolean leaveBank(int k) {
      int sx = site.x - x0, sz = site.z - z0, rx = k % 48 - sx, rz = k / 48 - sz;
      double r = Math.hypot(rx, rz);
      if (r < 4) return false;
      for (int z = minZ; z <= maxZ; z++)
        for (int x = minX; x <= maxX; x++) {
          int i = x + 48 * z;
          if (profile[i] == 0) continue;
          double distance = r - ((x - sx) * rx + (z - sz) * rz) / r;
          double slope = Relief.smooth((distance - 1.5) / 3.5);
          profile[i] = slope <= .055 ? 0 : Math.min(profile[i], slope);
        }
      return true;
    }

    // Keep only one contiguous mouth. Noise and root buffers can pinch off a tip.
    private boolean connected() {
      int start = (site.x - x0) + 48 * (site.z - z0);
      if (profile[start] == 0) return false;
      int[] queue = new int[profile.length];
      int size = 1;
      queue[0] = start;
      BitSet seen = new BitSet(profile.length);
      seen.set(start);
      int[] steps = {-1, 1, -48, 48};
      int left = 48, right = 0, near = 48, far = 0;
      for (int a = 0; a < size; a++) {
        int i = queue[a];
        left = Math.min(left, i % 48);
        right = Math.max(right, i % 48);
        near = Math.min(near, i / 48);
        far = Math.max(far, i / 48);
        for (int d : steps)
          if (profile[i + d] > 0 && !seen.get(i + d)) {
            seen.set(i + d);
            queue[size++] = i + d;
          }
      }
      if (size < (site.sinkhole ? 76 : 62)
          || (!site.sinkhole && Math.hypot(right - left, far - near) < 17)) return false;
      for (int i = 0; i < profile.length; i++) if (!seen.get(i)) profile[i] = 0;
      return true;
    }

    private boolean survey() {
      BitSet trunks = new BitSet();
      for (int z = minZ - 2; z <= maxZ + 2; z++)
        for (int x = minX - 2; x <= maxX + 2; x++) {
          int k = x + 48 * z;
          double near = 0;
          for (int b = Math.max(2, z - 2); b <= Math.min(45, z + 2); b++)
            for (int a = Math.max(2, x - 2); a <= Math.min(45, x + 2); a++)
              near = Math.max(near, profile[a + 48 * b]);
          if (near == 0) continue;
          var c = part(x, z);
          var type =
              c.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE)
                  ? Heightmap.Types.WORLD_SURFACE
                  : Heightmap.Types.WORLD_SURFACE_WG;
          int h = c.getHeight(type, x & 15, z & 15);
          if (c.isOutsideBuildHeight(h)) return false;
          // A tree canopy may overhang a neighboring chunk. Leave the leaves
          // intact and check the actual terrain and trunk underneath them.
          while (h >= 64) {
            var b = read(x, h, z);
            if (!b.is(BlockTags.LEAVES) && !b.isAir()) break;
            if (!b.getFluidState().isEmpty()) return false;
            h--;
          }
          if (h < 64 || h >= 316) return false;
          var biome = c.getNoiseBiome((x0 + x) >> 2, h >> 2, (z0 + z) >> 2);
          if (biome.is(BiomeTags.IS_OCEAN)
              || biome.is(BiomeTags.IS_RIVER)
              || biome.is(BiomeTags.IS_BEACH)
              || biome.is(Biomes.SWAMP)
              || biome.is(Biomes.MANGROVE_SWAMP)) return false;
          var roof = read(x, h, z);
          if (!roof.getFluidState().isEmpty() || roof.is(BlockTags.ICE)) return false;
          top[k] = h;
          if (profile[k] != 0 && roof.is(BlockTags.LOGS)) trunks.set(k);
        }
      for (int i = trunks.nextSetBit(0); i >= 0; i = trunks.nextSetBit(i + 1))
        if (!leaveBank(i)) return false;
      return connected();
    }

    // Validate the whole mouth before the first write. Read the actual terrain,
    // including vanilla caves and aquifers. A wet wall limits the cut above it.
    private boolean measure() {
      if (!survey()) return false;
      int low = 320, high = -1;
      for (int z = minZ; z <= maxZ; z++)
        for (int x = minX; x <= maxX; x++) {
          int k = x + 48 * z, h = top[k];
          if (profile[k] == 0) continue;
          low = Math.min(low, h);
          high = Math.max(high, h);
          double f = Relief.fault(seed, x0 + x, z0 + z, geology);
          double p = profile[k];
          double t =
              Relief.smooth((p - (site.sinkhole ? .58 : .29)) / (site.sinkhole ? .34 : .42))
                  * Relief.smooth((f - .38) / .5);
          int floor = h - (int) Math.floor(1 + p * (site.sinkhole ? 16 : 9) + .5) + 1;
          int base = (int) Math.round(floor + (JOIN - floor) * t);
          if (Math.abs(site.x - x0 - x) <= 1 && Math.abs(site.z - z0 - z) <= 1 && f > .72)
            base = JOIN;
          for (int y = h; y >= base; y--) {
            var block = read(x, y, z);
            if (!natural(block)
                || !read(x + 1, y, z).getFluidState().isEmpty()
                || !read(x - 1, y, z).getFluidState().isEmpty()
                || !read(x, y, z + 1).getFluidState().isEmpty()
                || !read(x, y, z - 1).getFluidState().isEmpty()
                || !read(x, y - 1, z).getFluidState().isEmpty()) {
              base = y + 3;
              break;
            }
          }
          if (base > h || reserved(x0 + x, z0 + z, base)) return false;
          bottom[k] = base;
        }
      return high - low <= 26;
    }

    // An opening needs an unobstructed two-by-two throat below the cap, not
    // just a dark top block. Never tunnel farther to manufacture a connection.
    boolean clear(int i) {
      if (bottom[i] != JOIN) return false;
      for (int y = JOIN - 1; y >= JOIN - 12; y--)
        if (!read(i % 48, y, i / 48).isAir()) return false;
      return true;
    }

    Passage passage;

    // Continue an already approved throat only to another natural void. Survey
    // the entire shaft before committing, keeping a dry ring around it.
    void daylight(int i) {
      int a = i % 48, b = i / 48;
      if (!skylight || reserved(x0 + a, z0 + b, -230)) return;
      int air = 0;
      for (int y = JOIN - 1; y >= -226; y--) {
        boolean empty = true;
        for (int x = a - 1; x <= a + 2; x++)
          for (int z = b - 1; z <= b + 2; z++) {
            var state = read(x, y, z);
            if (!state.getFluidState().isEmpty() || state.hasBlockEntity()) return;
            if (x >= a && x <= a + 1 && z >= b && z <= b + 1) {
              if (!natural(state)) return;
              empty &= state.isAir();
            }
          }
        air = empty ? air + 1 : 0;
        if (y < -143 && air >= 8) {
          bottom[i] = bottom[i + 1] = bottom[i + 48] = bottom[i + 49] = y + 1;
          return;
        }
      }
    }

    boolean joined() {
      int middle = site.x - x0 + 48 * (site.z - z0);
      for (int i : new int[] {middle, middle - 1, middle - 48, middle - 49})
        if (clear(i) && clear(i + 1) && clear(i + 48) && clear(i + 49)) {
          int high = Math.max(Math.max(top[i], top[i + 1]), Math.max(top[i + 48], top[i + 49]));
          daylight(i);
          passage = new Passage(x0 + i % 48, z0 + i / 48, high);
          return true;
        }
      return false;
    }

    boolean apply(WorldGenRegion region, StructureManager structures) {
      outline();
      if (!prepare(region, structures) || !measure() || !joined()) return false;
      for (int z = minZ; z <= maxZ; z++)
        for (int x = minX; x <= maxX; x++) {
          int k = x + z * 48;
          if (profile[k] != 0 && !region.ensureCanWrite(at.set(x0 + x, top[k], z0 + z)))
            return false;
        }
      for (int z = minZ; z <= maxZ; z++)
        for (int x = minX; x <= maxX; x++) {
          int k = x + z * 48;
          if (profile[k] == 0) continue;
          var c = part(x, z);
          // Excavate from the bottom so each heightmap only needs to find its
          // new top once. The normal protochunk path releases support ownership.
          for (int y = bottom[k]; y <= top[k]; y++)
            if (!read(x, y, z).isAir())
              c.setBlockState(at.set(x0 + x, y, z0 + z), CAVE_AIR.defaultBlockState(), false);
        }
      if (chunks[4] instanceof Owner owner) owner.terra$passage(passage);
      return true;
    }
  }
}
