package testmod;

import static testmod.Probe.require;

import descent.*;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.joml.Vector3d;

final class OceanProbe implements VerticalWindow.Sections, VerticalWindow.Ocean {
  private final LongOpenHashSet live = new LongOpenHashSet();
  private int changes;
  private int version = 1;

  public int revision() {
    return version;
  }

  public boolean hidden(int x, int z) {
    return version % 2 == 1 && Math.abs(x) < 12 && Math.abs(z) < 12;
  }

  public void onSectionAdded(int x, int y, int z) {
    require(live.add(SectionPos.asLong(x, y, z)), "duplicate ocean section");
    changes++;
  }

  public void onSectionRemoved(int x, int y, int z) {
    require(live.remove(SectionPos.asLong(x, y, z)), "unknown ocean section");
    changes++;
  }

  private void frames(VerticalWindow w, double y) {
    var pos = new Vector3d(0, y, 0);
    for (int i = 0; i < 128; i++) w.frame(pos, this);
    int before = changes;
    w.frame(pos, this);
    require(changes == before, "idle section churn");
  }

  private void window() {
    var w = new VerticalWindow(-127, 20, 10, 256, 2);
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.add(x, z);
    frames(w, 64);
    int original = live.size();
    require(original == 625 * 21 + 18, "normal view");
    w.ocean(this);
    frames(w, 64);
    int surface = live.size();
    require(
        surface == original - 529 * 2 - 18
            && live.contains(SectionPos.asLong(12, -6, 0))
            && live.contains(SectionPos.asLong(0, -4, 0))
            && !live.contains(SectionPos.asLong(0, -5, 0)),
        "ocean border");
    version++;
    frames(w, 64);
    require(live.size() == original, "water column opened");
    version++;
    frames(w, 64);
    require(live.size() == surface, "water column closed");
    frames(w, 62);
    require(
        live.size() == original && live.contains(SectionPos.asLong(0, -9, 0)), "underwater view");
    System.out.println(
        "PROBE ocean sections normal="
            + original
            + " surface="
            + surface
            + " diving="
            + live.size());
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.remove(x, z, this);
    require(live.isEmpty(), "ocean window leak");
    w.undergroundRange(12);
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.add(x, z);
    frames(w, -768);
    require(
        !live.contains(SectionPos.asLong(12, -48, 12))
            && live.contains(SectionPos.asLong(12, -48, 0))
            && live.contains(SectionPos.asLong(0, -60, 0)),
        "guarded cave visibility");
    System.out.println("PROBE underground sections before=" + original + " after=" + live.size());
    frames(w, 62);
    require(live.size() == original, "surface restored after cave");
    for (int x = -12; x <= 12; x++) for (int z = -12; z <= 12; z++) w.remove(x, z, this);
    require(live.isEmpty(), "cave window leaked");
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
    new OceanProbe().window();
  }
}
