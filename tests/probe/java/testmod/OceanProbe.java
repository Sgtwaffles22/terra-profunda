package testmod;

import static testmod.Probe.require;

import descent.*;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

final class OceanProbe {
  // Follow solid faces across chunk borders. Water directly below an arch
  // is intentional, but the span must reach rock through at least one pier.
  static void anchor(ServerLevel level, Strata source, BlockPos start) {
    var sampler = level.getChunkSource().randomState().sampler();
    var pending = new ArrayDeque<BlockPos>();
    var seen = new HashSet<BlockPos>();
    pending.add(start);
    seen.add(start);
    var faces = Direction.values();
    while (!pending.isEmpty()) {
      var at = pending.removeFirst();
      if (!level.getBlockState(at).isSolid()) continue;
      int bed = HadalOcean.seabed(sampler, at.getX(), at.getZ(), source);
      if (bed < level.getSeaLevel() && at.getY() <= bed) return;
      if (seen.size() > 16384) throw new AssertionError("oversized ocean fixture " + start);
      for (var face : faces) {
        var next = at.relative(face);
        if (seen.add(next)) pending.addLast(next);
      }
    }
    throw new AssertionError("floating ocean feature " + start);
  }

  static void check(LevelChunk c) {
    require(
        OceanMask.above(64, true) && !OceanMask.above(62, true) && !OceanMask.above(64, false),
        "water camera");
    var real = OceanMask.scan(c);
    require(real == OceanMask.FULL, "trench water missing");
    int[] faces = {0};
    real.emit(
        0,
        0,
        0,
        (a, b, u, v) -> {
          require(a == 0 && b == 0 && u == 16 && v == 16, "bad trench face");
          faces[0]++;
        });
    require(faces[0] == 1, "trench batch");
    var patch =
        OceanMask.sample(
            new OceanMask.Sample() {
              public boolean ocean(int x, int z) {
                return x >= 4;
              }

              public boolean water(int x, int y, int z) {
                return !(x == 5 && y == 62
                    || x == 6 && y == 32
                    || z == 7 && y == 41
                    || x == 10 && z == 9);
              }
            });
    int[][] drawn = new int[16][16];
    patch.emit(
        0,
        -16,
        -16,
        (a, b, u, v) -> {
          for (int x = a; x < u; x++) for (int z = b; z < v; z++) drawn[x + 16][z + 16]++;
        });
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        boolean wet = x >= 4 && x != 5 && x != 6 && z != 7 && !(x == 10 && z == 9);
        require(drawn[x][z] == (wet ? 1 : 0), "overlap or hidden opening");
      }
    require(
        OceanMask.height(0) == -34 && OceanMask.height(OceanMask.LAYERS - 1) == 14, "fade depths");
    int previous = 256;
    for (int layer = 0; layer < OceanMask.LAYERS; layer++) {
      int alpha = OceanMask.color(layer) >>> 24;
      require(alpha > 0 && alpha < previous && (alpha == 255) == (layer == 0), "fade order");
      previous = alpha;
    }
    // Probe a break at every possible Y, including each layer boundary.
    for (int gap = OceanMask.BOTTOM - 1; gap <= OceanMask.TOP; gap++) {
      int stop = gap;
      var sample =
          OceanMask.sample(
              new OceanMask.Sample() {
                public boolean ocean(int x, int z) {
                  return true;
                }

                public boolean water(int x, int y, int z) {
                  return y != stop || x != 7 || z != 8;
                }
              });
      require((sample == OceanMask.FULL) == (stop < OceanMask.BOTTOM), "unsafe cutoff");
      for (int l = 0; l < OceanMask.LAYERS; l++) {
        int[] coverage = {0};
        sample.emit(l, 0, 0, (a, b, u, v) -> coverage[0] += (u - a) * (v - b));
        require(coverage[0] == (stop >= OceanMask.height(l) ? 255 : 256), "gap at " + stop);
      }
    }
    int[] scans = {0};
    require(
        OceanMask.sample(
                    new OceanMask.Sample() {
                      public boolean ocean(int x, int z) {
                        return true;
                      }

                      public boolean allWater(int section) {
                        scans[0]++;
                        return true;
                      }

                      public boolean water(int x, int y, int z) {
                        throw new AssertionError("uniform water sampled");
                      }
                    })
                == OceanMask.FULL
            && scans[0] == 7,
        "palette skip");
    System.out.println("PROBE ocean fade 48-96 blocks, every water gap and uniform palette passed");
  }
}
