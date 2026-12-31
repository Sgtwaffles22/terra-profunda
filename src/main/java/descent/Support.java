package descent;

import it.unimi.dsi.fastutil.ints.*;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Transient ownership of terrain generated for a single protochunk. */
public final class Support {
  public interface Owner {
    Support descent$written();

    void descent$written(Support value);
  }

  private static final int MIN = -2032, HEIGHT = 2112;
  private int[] seabed;
  private int sea;

  private record Fall(int x, int z, int pool, int roof, Block fluid) {}

  private java.util.List<Fall> falls;

  // A chunk usually has no springs. Only record shafts we actually placed.
  void fall(int x, int z, int pool, int roof, Block fluid) {
    if (falls == null) falls = new java.util.ArrayList<>(2);
    falls.add(new Fall(x, z, pool, roof, fluid));
  }

  private static final int[] SIDES = {-1, 1, -16, 16};
  private final BitSet rock = new BitSet(HEIGHT * 256);
  // Allocate fluid and decoration masks by row. A sparse chunk pays only
  // for the rows it touches, and a deep ocean never grows or copies a mask.
  private static final int ROW = HEIGHT * 16;
  private final BitSet[] loose = new BitSet[16];

  private BitSet looseRow(int z) {
    if (loose[z] == null) loose[z] = new BitSet(ROW);
    return loose[z];
  }

  private static int index(int x, int y, int z) {
    return (x + 16 * z) * HEIGHT + y - MIN;
  }

  public static Support begin(ChunkAccess c) {
    if (!(c instanceof Owner owner)) return null;
    Support s = new Support();
    owner.descent$written(s);
    return s;
  }

  public static Support current(ChunkAccess c) {
    return c instanceof Owner owner ? owner.descent$written() : null;
  }

  public void release(BlockPos p) {
    if (p.getY() < MIN || p.getY() >= MIN + HEIGHT) return;
    int z = p.getZ() & 15, i = index(p.getX() & 15, p.getY(), z);
    rock.clear(i);
    if (loose[z] != null) loose[z].clear(i - z * ROW);
  }

  void run(int x, int y, int z) {
    int i = index(x, y, z);
    rock.set(i, i + 4);
  }

  public void track(int x, int y, int z, BlockState state) {
    if (y < MIN || y >= MIN + HEIGHT) return;
    int i = index(x, y, z);
    if (state.isAir() || state.hasBlockEntity()) {
      rock.clear(i);
      if (loose[z] != null) loose[z].clear(i - z * ROW);
    } else if (solid(state)) {
      rock.set(i);
      if (loose[z] != null) loose[z].clear(i - z * ROW);
    } else {
      rock.clear(i);
      looseRow(z).set(i - z * ROW);
    }
  }

  static void record(ChunkAccess c, int x, int y, int z, BlockState state) {
    Support s = current(c);
    if (s != null) s.track(x, y, z, state);
  }

  static void ocean(ChunkAccess c, int[] beds, int waterline, int[] ceilings) {
    Support s = current(c);
    if (s == null) return;
    s.seabed = beds.clone();
    s.sea = waterline;
    for (int i = 0; i < 256; i++)
      if (beds[i] + 1 < ceilings[i]) {
        int from = i * HEIGHT + beds[i] + 1 - MIN, to = i * HEIGHT + ceilings[i] - MIN;
        s.rock.clear(from, to);
        int z = i >> 4;
        s.looseRow(z).set(from - z * ROW, to - z * ROW);
      }
  }

  private static boolean solid(BlockState b) {
    return b.getFluidState().isEmpty() && (b.isSolid() || b.is(Blocks.NETHER_BRICK_FENCE));
  }

  public interface Neighbors {
    ChunkAccess at(int x, int z);
  }

  public static void finish(WorldGenRegion region, ChunkAccess chunk) {
    finish((x, z) -> region.getChunk(x, z, ChunkStatus.CARVERS, false), chunk);
  }

  public static void finish(Neighbors region, ChunkAccess chunk) {
    var s = current(chunk);
    if (s == null) return;
    ((Owner) chunk).descent$written(null);
    var check = new Check(s, chunk, region);
    try {
      check.inspect();
    } finally {
      if (check.spans.elements().length <= 65536) {
        check.spans.clear();
        SPANS.set(check.spans);
      }
    }
  }

  // Primitive work lists only. Detach before use for nested generation and
  // discard unusually large buffers instead of pinning them on each worker.
  private static final ThreadLocal<IntArrayList> SPANS = new ThreadLocal<>();

  private static final class Check {
    final Support owned;
    final ChunkAccess chunk;
    final Neighbors region;
    final ChunkAccess[] nearby = new ChunkAccess[9];
    final BitSet remaining;
    final IntArrayList spans;
    final IntArrayList edge = new IntArrayList();
    // Allocate a page only for each 16³ section the search visits. A thin
    // column can cross over 100 sections without reaching all nine chunks.
    private long[][] seen, pool;
    private final IntArrayList dirty = new IntArrayList();

    Check(Support owned, ChunkAccess c, Neighbors region) {
      this.owned = owned;
      this.chunk = c;
      this.region = region;
      // finish() detached this mask before starting the check. Consume it once
      // instead of cloning 66 KiB per chunk. No two components share a face.
      var buffer = SPANS.get();
      if (buffer != null) SPANS.set(null);
      spans = buffer == null ? new IntArrayList(2048) : buffer;
      remaining = owned.rock;
      nearby[4] = chunk;
    }

    BlockState read(ChunkAccess c, int x, int y, int z) {
      if (c.isOutsideBuildHeight(y)) return Blocks.AIR.defaultBlockState();
      return c.getSection(c.getSectionIndex(y)).getBlockState(x & 15, y & 15, z & 15);
    }

    void erase(int x, int y, int z) {
      var state = read(chunk, x, y, z);
      if (state.hasBlockEntity() || state.is(Blocks.BEDROCK) || state.isAir()) return;
      // Do not open holes through the sea or leave stale heightmaps at the seabed.
      boolean underwater = owned.seabed != null && y > owned.seabed[x + 16 * z] && y < owned.sea;
      var replacement = (underwater ? Blocks.WATER : Blocks.AIR).defaultBlockState();
      var pos = chunk.getPos().getBlockAt(x, y, z);
      chunk.setBlockState(pos, replacement, false);
    }

    void inspect() {
      // Each traversal removes complete vertical runs from the work list.
      // The solid graph cannot be held together by grass, mushrooms or liquids.
      for (int i = remaining.nextSetBit(0); i >= 0; i = remaining.nextSetBit(i + 1)) {
        spans.clear();
        edge.clear();
        visit(i);
        boolean supported = false;
        for (int h = 0; h < spans.size(); h += 2) {
          int a = spans.getInt(h), b = spans.getInt(h + 1), col = a / HEIGHT;
          int x = col & 15, z = col >> 4, low = a % HEIGHT + MIN, high = (b - 1) % HEIGHT + MIN;
          if (!supported) {
            supported =
                low <= chunk.getMinBuildHeight()
                    || solid(read(chunk, x, low - 1, z))
                    || solid(read(chunk, x, high + 1, z));
          }
          for (int d : SIDES) {
            boolean outside = d == -1 ? x == 0 : d == 1 ? x == 15 : d == -16 ? z == 0 : z == 15;
            if (!outside) {
              int start = a + d * HEIGHT, end = b + d * HEIGHT;
              while (start < end) {
                int next = remaining.nextSetBit(start);
                if (next < 0 || next >= end) break;
                start = visit(next);
              }
            }
          }
        }
        if (supported || connectedOutside()) continue;
        // A non-owned solid in a cave can also support an overhang from the side.
        if (attached()) continue;
        for (int h = 0; h < spans.size(); h += 2) {
          int a = spans.getInt(h), b = spans.getInt(h + 1), col = a / HEIGHT;
          for (int j = a; j < b; j++) {
            int y = j % HEIGHT + MIN;
            if (solid(read(chunk, col & 15, y, col >> 4))) erase(col & 15, y, col >> 4);
          }
        }
      }
      int[] waterEnds = waterEnds();
      for (int z = 0; z < 16; z++) {
        var row = owned.loose[z];
        if (row != null) inspectLoose(row, z, waterEnds);
      }
      if (owned.falls != null) for (var fall : owned.falls) checkFall(fall);
    }

    // A later carver or the component pass may have displaced a roof, a
    // landing pool, or just one cell in the shaft. Never remove foreign
    // edits, the pool itself or water that replaced the shaft in an ocean.
    private boolean groundedPool(Fall f) {
      // A later edit can leave the original pool height occupied by flowing
      // liquid or a foreign source suspended over air. Inspect down to the
      // actual bed, without following fluid out of the chunk or editing it.
      int y = f.pool;
      var state = read(chunk, f.x, y, f.z);
      if (!state.is(f.fluid) || !state.getFluidState().isSource()) return false;
      do {
        state = read(chunk, f.x, --y, f.z);
      } while (state.is(f.fluid));
      return solid(state);
    }

    private void checkFall(Fall f) {
      var row = owned.loose[f.z];
      if (row == null) return;
      int base = f.x * HEIGHT - MIN;
      if (owned.seabed != null && owned.seabed[f.x + 16 * f.z] < f.roof) return;
      boolean intact = solid(read(chunk, f.x, f.roof, f.z)) && groundedPool(f);
      for (int y = f.pool + 1; intact && y < f.roof; y++) {
        var state = read(chunk, f.x, y, f.z);
        intact =
            state.is(f.fluid) && state.getValue(LiquidBlock.LEVEL) == (y == f.roof - 1 ? 0 : 8);
      }
      if (intact) return;
      for (int y = f.pool + 1; y < f.roof; y++) {
        if (row.get(base + y) && read(chunk, f.x, y, f.z).is(f.fluid)) erase(f.x, y, f.z);
      }
    }

    void inspectLoose(BitSet row, int z, int[] waterEnds) {
      for (int i = row.nextSetBit(0); i >= 0; i = row.nextSetBit(i + 1)) {
        int x = i / HEIGHT, y = i % HEIGHT + MIN;
        var b = read(chunk, x, y, z);
        if (b.isAir() || solid(b) || b.hasBlockEntity()) continue;
        boolean liquid = !b.getFluidState().isEmpty();
        int top = y;
        if (liquid) {
          var fluid = b.getFluidState().getType();
          int limit = Math.min(MIN + HEIGHT, y + (row.nextClearBit(i) - i));
          boolean water =
              waterEnds != null
                  && fluid.isSame(Blocks.WATER.defaultBlockState().getFluidState().getType());
          while (top + 1 < limit) {
            int end = water ? waterEnds[(top + 1 - MIN) >> 4] : 0;
            if (end > 0) top = Math.min(limit, MIN + end) - 1;
            else if (fluid.isSame(read(chunk, x, top + 1, z).getFluidState().getType())) top++;
            else break;
          }
          i += top - y;
        }
        var floor = read(chunk, x, y - 1, z);
        if (solid(floor)) continue;
        if (liquid) {
          // A source-less segment can still touch a solid roof after a carver
          // removes the spring. Keep only continuous, source-fed hanging flows.
          if (b.getBlock() instanceof LiquidBlock && b.getValue(LiquidBlock.LEVEL) >= 8
              && solid(read(chunk, x, top + 1, z))
              && read(chunk, x, top, z).is(b.getBlock())
              && read(chunk, x, top, z).getFluidState().isSource()) {
            int h = y;
            while (h < top) {
              var stream = read(chunk, x, h, z);
              if (!stream.is(b.getBlock()) || stream.getValue(LiquidBlock.LEVEL) < 8) break;
              h++;
            }
            if (h == top) continue;
          }
          int below = y - 1;
          while (floor.getFluidState().getType().isSame(b.getFluidState().getType())) {
            floor = read(chunk, x, --below, z);
          }
          if (solid(floor)) continue;
        }
        for (int h = y; h <= top; h++) erase(x, h, z);
      }
    }

    // HadalOcean creates whole sections of water. Verify the actual palette
    // after carving, then skip only the part of a run we still own. A changed
    // section or custom storage always uses the ordinary per-block checks.
    int[] waterEnds() {
      if (owned.seabed == null) return null;
      int floor = MIN;
      for (int bed : owned.seabed) floor = Math.max(floor, bed);
      if (floor >= owned.sea - 16) return null;
      int[] ends = new int[HEIGHT >> 4];
      var water = Blocks.WATER.defaultBlockState();
      int end = 0;
      for (int y = (owned.sea - 16) & ~15; y > floor; y -= 16) {
        var section = chunk.getSection(chunk.getSectionIndex(y));
        if (section.getClass() == LevelChunkSection.class
            && section.getStates().getClass() == PalettedContainer.class
            && !section.maybeHas(s -> s != water)) {
          if (end == 0) end = y + 16 - MIN;
          ends[(y - MIN) >> 4] = end;
        } else end = 0;
      }
      return ends;
    }

    int visit(int i) {
      int base = (i / HEIGHT) * HEIGHT;
      int a = Math.max(base, remaining.previousClearBit(i) + 1),
          b = Math.min(base + HEIGHT, remaining.nextClearBit(i));
      remaining.clear(a, b);
      spans.add(a);
      spans.add(b);
      return b;
    }

    boolean attached() {
      // Restore just this component while distinguishing its own side faces
      // from foreign blocks. Already consumed components cannot be adjacent.
      if (spans.size() == 2) return attachedToForeignBlock();
      for (int h = 0; h < spans.size(); h += 2) remaining.set(spans.getInt(h), spans.getInt(h + 1));
      boolean attached = attachedToForeignBlock();
      for (int h = 0; h < spans.size(); h += 2)
        remaining.clear(spans.getInt(h), spans.getInt(h + 1));
      return attached;
    }

    boolean attachedToForeignBlock() {
      for (int h = 0; h < spans.size(); h += 2) {
        int a = spans.getInt(h), b = spans.getInt(h + 1), col = a / HEIGHT;
        for (int j = a; j < b; j++) {
          int x = col & 15, z = col >> 4, y = j % HEIGHT + MIN;
          for (int d : SIDES) {
            int u = x + d % 16, v = z + d / 16;
            if (u >= 0
                && v >= 0
                && u < 16
                && v < 16
                && !remaining.get(j + d * HEIGHT)
                && solid(read(chunk, u, y, v))) return true;
          }
        }
      }
      return false;
    }

    static int pack(int x, int y, int z) {
      return ((x + 16) << 18) | ((z + 16) << 12) | (y - MIN);
    }

    private boolean mark(int p) {
      int x = p >>> 18, z = (p >>> 12) & 63;
      int section = ((p & 4095) >>> 4) * 9 + (x >>> 4) * 3 + (z >>> 4);
      long[] bits = seen[section];
      if (bits == null) {
        int index = dirty.size();
        if (pool[index] == null) pool[index] = new long[16 * 16 / 4];
        bits = seen[section] = pool[index];
        dirty.add(section);
      }
      // Four columns of 16 blocks per word. Retain the original packed
      // position in the FIFO so stepping between neighbors stays cheap.
      int column = (x & 15) * 16 + (z & 15);
      int word = column >>> 2;
      long bit = 1L << (((column & 3) << 4) | (p & 15));
      if ((bits[word] & bit) != 0) return false;
      bits[word] |= bit;
      return true;
    }

    private void enqueue(int p) {
      if (mark(p)) edge.add(p);
    }

    private void startSearch() {
      if (seen == null) {
        seen = new long[(HEIGHT >> 4) * 9][];
        pool = new long[(HEIGHT >> 4) * 9][];
      }
      for (int j = 0; j < dirty.size(); j++) {
        java.util.Arrays.fill(pool[j], 0L);
        seen[dirty.getInt(j)] = null;
      }
      dirty.clear();
      for (int j = 0; j < edge.size(); j++) {
        int p = edge.getInt(j);
        mark(p);
        // Every solid contact was queued above. Do not expand back across it
        // into the same component and mistake its own volume for an anchor.
        int x = (p >>> 18) - 16, z = ((p >>> 12) & 63) - 16;
        int inward = x < 0 ? 1 << 18 : x >= 16 ? -(1 << 18) : z < 0 ? 1 << 12 : -(1 << 12);
        mark(p + inward);
      }
    }

    private static final int SEARCH_LIMIT = 16384;

    private ChunkAccess neighbor(int x, int z) {
      int dx = x >> 4, dz = z >> 4, index = 4 + dx + 3 * dz;
      if (nearby[index] == null) {
        var pos = chunk.getPos();
        nearby[index] = region.at(pos.x + dx, pos.z + dz);
      }
      return nearby[index];
    }

    // Only use the already generated one-chunk halo. Never create a ticket or
    // edit a neighbor. An unavailable or unbounded connection is left intact.
    private boolean crossesNeighbor(int x, int y, int z) {
      int dx = x < 0 ? -1 : x >= 16 ? 1 : 0, dz = z < 0 ? -1 : z >= 16 ? 1 : 0;
      var other = neighbor(x, z);
      if (other == null) return true;
      for (int i = 0; i < 16; i++) if (!solid(read(other, x + i * dx, y, z + i * dz))) return false;
      return true;
    }

    boolean connectedOutside() {
      int attempts = 4;
      // Collect border cells only for components that still need a halo test.
      // A long face against water or air must not exhaust the budget before
      // we reach a short, detached spur on the other side of the seam.
      for (int h = 0; h < spans.size(); h += 2) {
        int a = spans.getInt(h), b = spans.getInt(h + 1), col = a / HEIGHT;
        int x = col & 15, z = col >> 4;
        if (x != 0 && x != 15 && z != 0 && z != 15) continue;
        if (region == null) return true;
        for (int d : SIDES) {
          int u = x + d % 16, v = z + d / 16;
          if (u >= 0 && u < 16 && v >= 0 && v < 16) continue;
          // A continuous line to the far face proves the same result as
          // the flood fill. On a miss, preserve its exact order and budget.
          if (attempts > 0) {
            attempts--;
            if (crossesNeighbor(u, MIN + (a % HEIGHT + (b - 1) % HEIGHT) / 2, v)) return true;
          }
          var other = neighbor(u, v);
          if (other == null) return true;
          for (int y = a % HEIGHT + MIN; y <= (b - 1) % HEIGHT + MIN; y++) {
            if (!solid(read(other, u, y, v))) continue;
            if (edge.size() >= SEARCH_LIMIT) return true;
            edge.add(pack(u, y, v));
          }
        }
      }
      if (edge.isEmpty()) return false;
      // Each starting cell has exactly one face neighbor inside the chunk, so
      // the initial list is already unique. Mark it only on the first expansion.
      boolean expanded = false;
      // Mark at insertion. Count only solid cells towards the conservative
      // cutoff. Each can enqueue at most six neighbors.
      int connected = 0;
      for (int i = 0; i < edge.size(); i++) {
        int p = edge.getInt(i);
        int x = (p >>> 18) - 16, z = ((p >>> 12) & 63) - 16, y = (p & 4095) + MIN;
        var other = neighbor(x, z);
        if (other == null) return true;
        if (!solid(read(other, x, y, z))) continue;
        if (x <= -16
            || z <= -16
            || x >= 31
            || z >= 31
            || y <= chunk.getMinBuildHeight()
            || y >= MIN + HEIGHT - 1
            || ++connected >= SEARCH_LIMIT) return true;
        if (!expanded) {
          startSearch();
          expanded = true;
        }
        enqueue(p + 1);
        enqueue(p - 1);
        enqueue(p + (1 << 12));
        enqueue(p - (1 << 12));
        enqueue(p + (1 << 18));
        enqueue(p - (1 << 18));
      }
      return false;
    }
  }
}
