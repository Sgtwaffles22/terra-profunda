package descent;

import static net.minecraft.world.level.block.Blocks.*;

import descent.gear.Equipment;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Independent of the terrain random sequence and scoped to the owner's feature pass. */
public final class Caches {
  private Caches() {}

  public enum Band {
    REEL("belay_reel", -700, -300, 6130),
    PIKE("rift_pike", -1300, -900, 6131),
    VISOR("ghostglass_visor", -1910, -1790, 6132),
    HAMMER("seam_hammer", -2027, -2002, 6133);
    public final String relic;
    public final int low, high;
    private final int salt;

    Band(String relic, int low, int high, int salt) {
      this.relic = relic;
      this.low = low;
      this.high = high;
      this.salt = salt;
    }

    public ChunkPos owner(long seed, int rx, int rz) {
      long h = Terrain.hash(seed, rx, salt, rz);
      return new ChunkPos(
          rx * 12 + Math.floorMod((int) h, 12), rz * 12 + Math.floorMod((int) (h >>> 32), 12));
    }

    public boolean candidate(long seed, ChunkPos p) {
      return owner(seed, Math.floorDiv(p.x, 12), Math.floorDiv(p.z, 12)).equals(p);
    }
  }

  private static final Band[] BANDS = Band.values();
  private static final Set<Block> NATURAL =
      Set.of(
          STONE,
          DEEPSLATE,
          TUFF,
          ANDESITE,
          GRANITE,
          DIORITE,
          CALCITE,
          DRIPSTONE_BLOCK,
          BLACKSTONE,
          BASALT,
          SMOOTH_BASALT,
          POLISHED_BASALT,
          NETHERRACK,
          SOUL_SOIL,
          CRIMSON_NYLIUM,
          WARPED_NYLIUM,
          AMETHYST_BLOCK,
          OBSIDIAN,
          CRYING_OBSIDIAN);

  public static void place(
      WorldGenRegion region,
      ChunkGenerator generator,
      ChunkAccess chunk,
      StructureManager structures) {
    if (region instanceof DistantWork.Region
        || structures instanceof DistantWork.Structures
        || !(generator.getBiomeSource() instanceof Strata)
        || chunk.getMinBuildHeight() != Depth.BEYOND
        || !(chunk instanceof ProtoChunk)
        || chunk instanceof ImposterProtoChunk
        || chunk.getPersistedStatus().isOrAfter(ChunkStatus.FEATURES)
        || !structures.shouldGenerateStructures()
        || region.getLevel().dimension() != Level.OVERWORLD
        || !region.getCenter().equals(chunk.getPos())) return;
    long seed = region.getSeed();
    for (var b : BANDS) {
      if (!b.candidate(seed, chunk.getPos())) continue;
      var sites = reserves(chunk, structures);
      if (sites == null) return;
      var pos = find(seed, chunk, b, sites);
      if (pos != null)
        chunk.setBlockState(pos, Equipment.cache(b.relic).defaultBlockState(), false);
    }
  }

  private static List<BoundingBox> reserves(ChunkAccess c, StructureManager structures) {
    if (!c.hasAnyStructureReferences()) return List.of();
    for (var set : c.getAllReferences().values()) {
      var it = set.iterator();
      while (it.hasNext())
        if (c.getPos().getChessboardDistance(new ChunkPos(it.nextLong())) > 8) return null;
    }
    var boxes = new ArrayList<BoundingBox>();
    for (var start : structures.startsForStructure(c.getPos(), s -> true))
      for (var piece : start.getPieces()) boxes.add(piece.getBoundingBox());
    return boxes;
  }

  /** Try ledges in a small interior patch of this one chunk. No region lookups or excavation. */
  public static BlockPos find(long seed, ChunkAccess c, Band band, List<BoundingBox> reserved) {
    if (c.getMinBuildHeight() > band.low - 2 || c.getMaxBuildHeight() <= band.high + 1) return null;
    var cp = c.getPos();
    long rng = Terrain.hash(seed, cp.x, band.salt + 19, cp.z);
    int offset = (int) rng & 63, step = ((int) (rng >>> 6) & 63) | 1;
    int height = band.high - band.low + 1;
    int first = (int) ((rng >>> 12) % height);
    var p = new BlockPos.MutableBlockPos();
    int attempts = band == Band.VISOR ? 64 : 12;
    for (int i = 0; i < attempts; i++) {
      int index = (offset + step * i) & 63;
      int x = cp.getMinBlockX() + 4 + (index & 7), z = cp.getMinBlockZ() + 4 + (index >> 3);
      for (int j = 0; j < height; j++) {
        int y = band.low + (first + j) % height;
        if (!c.getBlockState(p.set(x, y, z)).isAir() || !rock(c, p.set(x, y - 1, z))) continue;
        var spot = new BlockPos(x, y, z);
        if (safe(c, spot, reserved)) return spot;
      }
    }
    return null;
  }

  private static boolean rock(ChunkAccess c, BlockPos p) {
    var s = c.getBlockState(p);
    return NATURAL.contains(s.getBlock())
        && s.getFluidState().isEmpty()
        && !s.hasBlockEntity()
        && s.isCollisionShapeFullBlock(c, p);
  }

  public static boolean safe(ChunkAccess c, BlockPos pos, List<BoundingBox> reserved) {
    int x = pos.getX(), y = pos.getY(), z = pos.getZ();
    int a = x - c.getPos().getMinBlockX(), b = z - c.getPos().getMinBlockZ();
    if (a < 4
        || a > 11
        || b < 4
        || b > 11
        || y < c.getMinBuildHeight() + 2
        || y + 2 >= c.getMaxBuildHeight()) return false;
    for (var box : reserved)
      if (box.intersects(new BoundingBox(x - 4, y - 4, z - 4, x + 4, y + 4, z + 4))) return false;
    var p = pos.mutable();
    boolean accessible = false;
    for (int dx = -2; dx <= 2; dx++)
      for (int dz = -2; dz <= 2; dz++) {
        int ring = Math.max(Math.abs(dx), Math.abs(dz));
        if (ring < 2
            && (!rock(c, p.set(x + dx, y - 1, z + dz)) || !rock(c, p.set(x + dx, y - 2, z + dz))))
          return false;
        boolean clear = true;
        for (int h = -1; h <= 2; h++) {
          var s = c.getBlockState(p.set(x + dx, y + h, z + dz));
          if (!s.getFluidState().isEmpty()
              || s.hasBlockEntity()
              || s.is(FIRE)
              || s.is(SOUL_FIRE)
              || s.is(MAGMA_BLOCK)) return false;
          if ((h == 0 || h == 1) && !s.isAir()) clear = false;
        }
        if (ring < 2 && !clear) return false;
        if (ring == 2
            && (dx == 0 || dz == 0)
            && clear
            && rock(c, p.set(x + dx, y - 1, z + dz))
            && c.getBlockState(p.set(x + dx * 3 / 2, y, z + dz * 3 / 2)).isAir()
            && c.getBlockState(p.set(x + dx * 3 / 2, y + 1, z + dz * 3 / 2)).isAir())
          accessible = true;
      }
    return accessible;
  }
}
