package descent;

import it.unimi.dsi.fastutil.ints.*;
import java.util.BitSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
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
  private static final int[] SIDES = {-1, 1, -16, 16};
  private final BitSet rock = new BitSet(HEIGHT * 256);
  private final BitSet loose = new BitSet();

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
    int i = index(p.getX() & 15, p.getY(), p.getZ() & 15);
    rock.clear(i);
    loose.clear(i);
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
      loose.clear(i);
    } else if (solid(state)) {
      rock.set(i);
      loose.clear(i);
    } else {
      rock.clear(i);
      loose.set(i);
    }
  }

  static void record(ChunkAccess c, int x, int y, int z, BlockState state) {
    Support s = current(c);
    if (s != null) s.track(x, y, z, state);
  }

  static void ocean(ChunkAccess c, int[] beds, int waterline) {
    Support s = current(c);
    if (s == null) return;
    s.seabed = beds.clone();
    s.sea = waterline;
    for (int i = 0; i < 256; i++)
      if (beds[i] + 1 < waterline) {
        int from = i * HEIGHT + beds[i] + 1 - MIN, to = i * HEIGHT + waterline - MIN;
        s.rock.clear(from, to);
        s.loose.set(from, to);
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
    new Check(s, chunk, region).inspect();
  }

  private static final class Check {
    final Support owned;
    final ChunkAccess chunk;
    final Neighbors region;
    final ChunkAccess[] nearby = new ChunkAccess[9];
    final BitSet remaining;
    final IntArrayList spans = new IntArrayList();
    final IntArrayList edge = new IntArrayList();
    final IntOpenHashSet seen = new IntOpenHashSet();

    Check(Support owned, ChunkAccess c, Neighbors region) {
      this.owned = owned;
      this.chunk = c;
      this.region = region;
      remaining = (BitSet) owned.rock.clone();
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
        seen.clear();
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
            if (outside) {
              if (!supported)
                for (int y = low; y <= high; y++) edge.add(pack(x + d % 16, y, z + d / 16));
            } else {
              int end = b + d * HEIGHT;
              for (int j = remaining.nextSetBit(a + d * HEIGHT);
                  j >= 0 && j < end;
                  j = remaining.nextSetBit(j + 1)) visit(j);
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
      for (int i = owned.loose.nextSetBit(0); i >= 0; i = owned.loose.nextSetBit(i + 1)) {
        int col = i / HEIGHT, x = col & 15, z = col >> 4, y = i % HEIGHT + MIN;
        var b = read(chunk, x, y, z);
        if (b.isAir() || solid(b) || b.hasBlockEntity()) continue;
        boolean liquid = !b.getFluidState().isEmpty();
        int top = y;
        if (liquid) {
          while (top + 1 < MIN + HEIGHT
              && owned.loose.get(i + top - y + 1)
              && b.getFluidState()
                  .getType()
                  .isSame(read(chunk, x, top + 1, z).getFluidState().getType())) top++;
          i += top - y;
        }
        var floor = read(chunk, x, y - 1, z);
        if (solid(floor)) continue;
        if (liquid
            && (floor.getFluidState().getType().isSame(b.getFluidState().getType())
                || (solid(read(chunk, x, top + 1, z))
                    && b.getBlock() instanceof LiquidBlock
                    && b.getValue(LiquidBlock.LEVEL) >= 8))) continue;
        for (int h = y; h <= top; h++) erase(x, h, z);
      }
    }

    void visit(int i) {
      int base = (i / HEIGHT) * HEIGHT;
      int a = Math.max(base, remaining.previousClearBit(i) + 1),
          b = Math.min(base + HEIGHT, remaining.nextClearBit(i));
      remaining.clear(a, b);
      spans.add(a);
      spans.add(b);
    }

    boolean attached() {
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
                && !owned.rock.get(j + d * HEIGHT)
                && solid(read(chunk, u, y, v))) return true;
          }
        }
      }
      return false;
    }

    static int pack(int x, int y, int z) {
      return ((x + 16) << 18) | ((z + 16) << 12) | (y - MIN);
    }

    // Only use the already generated one-chunk halo. Never create a ticket or
    // edit a neighbor. An unavailable or unbounded connection is left intact.
    boolean connectedOutside() {
      for (int i = 0; i < edge.size(); i++) {
        int p = edge.getInt(i);
        if (!seen.add(p)) continue;
        int x = (p >>> 18) - 16, z = ((p >>> 12) & 63) - 16, y = (p & 4095) + MIN;
        int dx = x >> 4, dz = z >> 4, index = 4 + dx + 3 * dz;
        if (nearby[index] == null) {
          var pos = chunk.getPos();
          if (region == null) return true;
          nearby[index] = region.at(pos.x + dx, pos.z + dz);
          if (nearby[index] == null) return true;
        }
        if (!solid(read(nearby[index], x, y, z))) continue;
        if (x <= -16
            || z <= -16
            || x >= 31
            || z >= 31
            || y <= chunk.getMinBuildHeight()
            || y >= MIN + HEIGHT - 1
            || seen.size() > 8192) return true;
        edge.add(p + 1);
        edge.add(p - 1);
        edge.add(p + (1 << 12));
        edge.add(p - (1 << 12));
        edge.add(p + (1 << 18));
        edge.add(p - (1 << 18));
      }
      return false;
    }
  }
}
