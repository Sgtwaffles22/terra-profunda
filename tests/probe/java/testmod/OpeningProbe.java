package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class OpeningProbe {
  private record Capture(int[] top, int[] bottom, boolean[] cut, int area, int depth) {}

  private static final Map<SurfaceOpenings.Site, Capture> completed = new ConcurrentHashMap<>();

  private static int x0(SurfaceOpenings.Site s) {
    return s.owner().getMinBlockX() - 16;
  }

  private static int z0(SurfaceOpenings.Site s) {
    return s.owner().getMinBlockZ() - 16;
  }

  private static int key(SurfaceOpenings.Site s) {
    return s.x() - x0(s) + 48 * (s.z() - z0(s));
  }

  // Runs on the worker, directly after the edit and before biome decoration.
  public static void record(
      SurfaceOpenings.Site s,
      int[] top,
      int[] bottom,
      double[] profile,
      ChunkAccess[] chunks,
      List<BoundingBox> pieces) {
    int area = 0, depth = 0;
    var p = new BlockPos.MutableBlockPos();
    boolean[] cut = new boolean[profile.length];
    for (int i = 0; i < profile.length; i++) {
      if (profile[i] == 0) continue;
      int x = x0(s) + i % 48, z = z0(s) + i / 48;
      cut[i] = true;
      area++;
      var c = chunks[(i % 48 >> 4) + 3 * (i / 48 >> 4)];
      require(c.getPos().x == (x >> 4) && c.getPos().z == (z >> 4), "wrong chunk");
      require(top[i] >= 64 && bottom[i] >= -76 && bottom[i] <= top[i], "outside cap");
      var biome = c.getNoiseBiome(x >> 2, top[i] >> 2, z >> 2);
      require(
          !biome.is(BiomeTags.IS_OCEAN)
              && !biome.is(BiomeTags.IS_RIVER)
              && !biome.is(BiomeTags.IS_BEACH),
          "wet biome");
      for (var box : pieces) {
        int pad = box.maxY() >= 48 ? 7 : 4;
        require(
            x < box.minX() - pad
                || x > box.maxX() + pad
                || z < box.minZ() - pad
                || z > box.maxZ() + pad
                || bottom[i] > box.maxY() + pad,
            "structure clearance");
      }
      for (int y = bottom[i]; y <= top[i]; y++) {
        require(c.getBlockState(p.set(x, y, z)).isAir(), "missed block");
        depth++;
        for (Direction d : Direction.values()) {
          p.set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
          int j = ((p.getX() - x0(s)) >> 4) + 3 * ((p.getZ() - z0(s)) >> 4);
          require(chunks[j].getFluidState(p).isEmpty(), "exposed fluid at " + p);
        }
      }
    }
    require(cut[key(s)] && bottom[key(s)] == -76, "center sealed");
    var linked = new BitSet();
    var q = new ArrayDeque<Integer>();
    q.add(key(s));
    linked.set(key(s));
    while (!q.isEmpty()) {
      int i = q.remove();
      for (int j : new int[] {i - 1, i + 1, i - 48, i + 48})
        if (cut[j] && !linked.get(j)) {
          q.add(j);
          linked.set(j);
        }
    }
    require(linked.cardinality() == area, "disconnected surface pits");
    require(area > 30 && depth > 1000, "undersized opening");
    require(
        completed.putIfAbsent(s, new Capture(top, bottom, cut, area, depth)) == null,
        "duplicate owner");
  }

  static void verifySelections(long seed, Geology g) {
    int[] count = new int[4];
    int holes = 0;
    var zero = g.with(Geology.Field.FAULTS, 0);
    for (int x = -24; x < 24; x++)
      for (int z = -24; z < 24; z++) {
        require(SurfaceOpenings.site(seed, x, z, zero, 3) == null, "disabled faults");
        var last = (SurfaceOpenings.Site) null;
        for (int mode = 0; mode < 4; mode++) {
          var s = SurfaceOpenings.site(seed, x, z, g, mode);
          require(last == null || last.equals(s), "frequency moved a site");
          if (s == null) continue;
          last = s;
          require(s.owner().x >> 3 == x && s.owner().z >> 3 == z, "tile boundary");
          require(
              (s.owner().x & 7) > 0
                  && (s.owner().x & 7) < 7
                  && (s.owner().z & 7) > 0
                  && (s.owner().z & 7) < 7,
              "no margin");
          require(Relief.fault(seed, s.x(), s.z(), g) > .935, "no fault");
          require(
              SurfaceOpenings.protectedSpawn(s, new BlockPos(s.x() + 191, 97, s.z()))
                  && !SurfaceOpenings.protectedSpawn(s, new BlockPos(s.x() + 192, 97, s.z())),
              "spawn radius");
          count[mode]++;
          if (mode == 2 && s.sinkhole()) holes++;
        }
      }
    require(
        count[0] == 0 && count[1] > 0 && count[1] < count[2] && count[2] < count[3], "bad density");
    require(holes > 0 && holes * 2 < count[2], "shape distribution");
    System.out.println(
        "PROBE nested candidate counts=" + Arrays.toString(count) + " wide=" + holes);
  }

  private static int floor(ChunkAccess c, BlockPos.MutableBlockPos p, int x, int z, int h) {
    for (int y = h; y >= c.getMinBuildHeight(); y--) {
      var state = c.getBlockState(p.set(x, y, z));
      if (!state.isAir()
          && (!state.getFluidState().isEmpty() || !state.getCollisionShape(c, p).isEmpty()))
        return y;
    }
    return c.getMinBuildHeight() - 1;
  }

  private static boolean passable(ChunkAccess c, BlockPos.MutableBlockPos p, int x, int z, int h) {
    for (int y = h; y >= -88; y--) if (!c.getBlockState(p.set(x, y, z)).isAir()) return false;
    return true;
  }

  static String verifyFull(ServerLevel l, SurfaceOpenings.Site s, Capture v) {
    var p = new BlockPos.MutableBlockPos();
    int mid = key(s);
    var parts = new ChunkAccess[9];
    for (int n = 0; n < 9; n++)
      parts[n] = l.getChunk(s.owner().x + n % 3 - 1, s.owner().z + n / 3 - 1);
    boolean[] clear = new boolean[v.cut.length];
    int through = 0, sky = 0, wet = 0, isolated = 0;
    var data = java.nio.ByteBuffer.allocate(48 * 48 * 6);

    int geode = 0;
    for (int x = s.x() - 9; x <= s.x() + 9; x++)
      for (int z = s.z() - 9; z <= s.z() + 9; z++) {
        var c = parts[((x - x0(s)) >> 4) + 3 * ((z - z0(s)) >> 4)];
        for (int y = -76; y < 33; y++) {
          var state = c.getBlockState(p.set(x, y, z));
          if (state.is(AMETHYST_BLOCK) || state.is(BUDDING_AMETHYST)) geode++;
        }
      }
    for (int i = 0; i < v.cut.length; i++) {
      if (!v.cut[i]) continue;
      int x = x0(s) + i % 48, z = z0(s) + i / 48;
      var c = parts[(i % 48 >> 4) + 3 * (i / 48 >> 4)];
      int h = v.top[i];
      int first = floor(c, p, x, z, h);

      int reported = c.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
      int real = 319;
      while (real > l.getMinBuildHeight() && c.getBlockState(p.set(x, real, z)).isAir()) real--;
      data.putShort(6 * i, (short) h);
      data.putShort(6 * i + 2, (short) first);
      data.putShort(6 * i + 4, (short) reported);

      require(
          real == reported,
          "stale heightmap " + x + " " + z + " found " + real + " expected " + reported);
      clear[i] = first < -88;
      if (clear[i]) through++;
      if (reported < -88) sky++;
      for (int y = h; y >= v.bottom[i]; y--) {
        var state = c.getBlockState(p.set(x, y, z));
        if (!state.getFluidState().isEmpty()) wet++;
        if (state.isAir() || state.is(BlockTags.LEAVES)) continue;
        boolean linked = false;
        for (Direction d : Direction.values()) {
          p.set(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ());
          int j = ((p.getX() - x0(s)) >> 4) + 3 * ((p.getZ() - z0(s)) >> 4);
          if (!parts[j].getBlockState(p).isAir()) {
            linked = true;
            break;
          }
        }
        if (!linked) isolated++;
      }
    }
    boolean throat = false;
    for (int j : new int[] {mid, mid - 1, mid - 48, mid - 49})
      if (clear[j] && clear[j + 1] && clear[j + 48] && clear[j + 49]) throat = true;
    if (!throat) {
      for (int j = mid - 48; j <= mid + 48; j += 48)
        for (int i = j - 1; i <= j + 1; i++) {
          int x = x0(s) + i % 48, z = z0(s) + i / 48;
          var c = parts[(i % 48 >> 4) + 3 * (i / 48 >> 4)];
          int y = floor(c, p, x, z, v.top[i]);
          System.out.println(
              "PROBE BLOCKAGE "
                  + s.x()
                  + ","
                  + s.z()
                  + " offset "
                  + (i - mid)
                  + " top="
                  + v.top[i]
                  + " base="
                  + v.bottom[i]
                  + " first="
                  + y
                  + " "
                  + c.getBlockState(p.set(x, y, z)));
        }
    }
    require(throat, "throat blocked after decoration at " + s);
    require(wet == 0 && isolated == 0, "wet=" + wet + " isolated=" + isolated + " " + s);
    if (Boolean.getBoolean("descentprobe.maps"))
      System.out.println(
          "PROBE MAP "
              + s.x()
              + " "
              + s.z()
              + " "
              + x0(s)
              + " "
              + z0(s)
              + " "
              + Base64.getEncoder().encodeToString(data.array()));
    return " area="
        + v.area
        + " through="
        + through
        + " sky="
        + sky
        + " wet="
        + wet
        + " isolated="
        + isolated
        + " geode="
        + geode;
  }

  static void run(ServerLevel l) throws ReflectiveOperationException {
    OpeningGuards.run(l);
    var gen = l.getChunkSource().getGenerator();
    var source = (Strata) gen.getBiomeSource();
    long seed = l.getSeed();
    var spawn = l.getLevelData().getSpawnPos();
    int mode = source.options.openings();
    boolean off = Boolean.getBoolean("descentprobe.off");
    require(mode == (off ? 0 : 2) && SurfaceOpenings.enabled(source) != off, "preset");
    verifySelections(seed, source.geo);
    var state = l.getChunkSource().randomState();
    var climate = state.sampler();
    var sites = new ArrayList<SurfaceOpenings.Site>();
    var wetSites = new ArrayList<SurfaceOpenings.Site>();
    int total = 0, wide = 0;
    for (int r = 0; r <= 16; r++)
      for (int x = -r; x <= r; x++)
        for (int z = -r; z <= r; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
          var s = SurfaceOpenings.site(seed, x, z, source.geo, 2);
          if (s == null
              || SurfaceOpenings.protectedSpawn(s, spawn)
              || SurfaceOpenings.protectedSpawn(s, BlockPos.ZERO)) continue;
          total++;
          if (s.sinkhole()) wide++;
          if (climate
                  .continentalness()
                  .compute(new DensityFunction.SinglePointContext(s.x(), 64, s.z()))
              < -.14) {
            if (wetSites.size() < 2
                && gen.getBaseHeight(s.x(), s.z(), Heightmap.Types.OCEAN_FLOOR_WG, l, state) - 1
                    < 58) wetSites.add(s);
            continue;
          }
          int h = gen.getBaseHeight(s.x(), s.z(), Heightmap.Types.OCEAN_FLOOR_WG, l, state) - 1;
          if (h >= 65) sites.add(s);
        }
    System.out.println(
        "PROBE mode="
            + mode
            + " area="
            + (33 * 128)
            + " squared sites="
            + total
            + " wide="
            + wide
            + " likely dry="
            + sites.size());
    int sampled = 0, cracks = 0, holes = 0;
    int limit = Integer.getInteger("descentprobe.count", 16);
    if (Boolean.getBoolean("descentprobe.reverse"))
      Collections.reverse(sites.subList(0, Math.min(sites.size(), limit)));
    boolean wooded = Boolean.getBoolean("descentprobe.wooded");
    if (wooded) {
      require(seed == 93781 && Boolean.getBoolean("descentprobe.large"), "wooded fixture seed");
      sites.removeIf(site -> site.x() != -548 || site.z() != -1468);
      require(sites.size() == 1, "wooded location missing");
    }
    for (var site : sites) {
      if (sampled >= limit) break;
      int x = site.x(), z = site.z(), cx = x >> 4, cz = z >> 4;
      var c = l.getChunk(cx, cz, ChunkStatus.CARVERS, true);
      int before = c.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x & 15, z & 15);
      var p = new BlockPos.MutableBlockPos();
      boolean preOpen = passable(c, p, x, z, -77);
      if (wooded) l.getChunk(cx + 2, cz);
      var actual = l.getChunk(cx, cz);
      int first = floor(actual, p, x, z, before);
      var capture = completed.get(site);
      String checks = "";
      if (capture != null) {
        if (!preOpen || first >= -88 || off)
          System.out.println(
              "PROBE obstruction x="
                  + x
                  + " z="
                  + z
                  + " preOpen="
                  + preOpen
                  + " first="
                  + first
                  + " state="
                  + actual.getBlockState(p.set(x, first, z))
                  + " original="
                  + before
                  + " top="
                  + capture.top[key(site)]);
        require(preOpen && first < -88 && !off, "obstructed passage at " + site);
        if (site.sinkhole()) holes++;
        else cracks++;
        checks = verifyFull(l, site, capture);
      } else require(first >= -76, "untracked opening");
      if (wooded) {
        require(capture != null, "tree cancelled the entire cut");
        var neighbor = l.getChunk(cx + 1, cz);
        int root = 123;
        while (root > 64 && neighbor.getBlockState(p.set(x + 7, root, z)).is(BlockTags.LOGS))
          root--;
        require(root < 123 && root > 65, "birch trunk missing");
        for (int y = root; y >= root - 2; y--)
          require(neighbor.getBlockState(p.set(x + 7, y, z)).isSolid(), "unsupported trunk");
        System.out.println("PROBE rooted birch on Y " + root + " and open central crack passed");
      }
      System.out.println(
          "PROBE "
              + (site.sinkhole() ? "sinkhole" : "crack")
              + " x="
              + x
              + " z="
              + z
              + " rim="
              + before
              + " exposed="
              + first
              + checks);
      sampled++;
    }
    for (var s : wetSites) {
      l.getChunk(s.owner().x, s.owner().z);
      require(!completed.containsKey(s), "water opening");
    }
    for (var s : completed.keySet())
      require(
          !SurfaceOpenings.protectedSpawn(s, spawn)
              && !SurfaceOpenings.protectedSpawn(s, BlockPos.ZERO),
          "spawn clearance");
    if (off) require(completed.isEmpty(), "openings disabled");
    if (!off
        && seed == 42
        && limit >= 12
        && !Boolean.getBoolean("descentprobe.large")
        && source.integrated) require(cracks > 0 && holes > 0, "missing shape");
    System.out.println(
        "PROBE terrain complete checked="
            + sampled
            + " cracks="
            + cracks
            + " holes="
            + holes
            + " wet sites excluded="
            + wetSites.size());
  }
}
