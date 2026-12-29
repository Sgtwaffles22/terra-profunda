package descent.client;

import static descent.client.PitMesh.*;

/** Exercise the same mesh builder that feeds the cached GPU buffers. */
public final class PitMeshProbe implements Surface, Sink {
  int east = -1640, points, tops, sides;
  final int[] vx = new int[4], vy = new int[4], vz = new int[4];

  static void require(boolean ok) {
    if (!ok) throw new AssertionError("pit mesh");
  }

  public int height(int x, int z) {
    return x < 64 ? -1538 : east;
  }

  public int color(int x, int y, int z) {
    return 0x8c7864;
  }

  public void point(int x, int y, int z, int color) {
    int n = points++ & 3;
    vx[n] = x;
    vy[n] = y;
    vz[n] = z;
    require(
        x >= 0 && x <= 64 && z >= 0 && z <= 64 && y >= -2032 && y <= -127 && (color >>> 24) == 255);
    if (n != 3) return;
    if (vy[0] == vy[2]) {
      require((vz[1] - vz[0]) * (vx[2] - vx[0]) - (vx[1] - vx[0]) * (vz[2] - vz[0]) == STEP * STEP);
      tops++;
    } else {
      // Only one side of a tile boundary should emit walls. The west tile is higher here.
      require(vx[0] == 0 && vx[2] == 0 && vz[1] < vz[0] && vy[2] > vy[0]);
      sides++;
    }
  }

  void run() {
    var a = new PitMesh();
    var b = new PitMesh();
    require(a.sample(this, 0, 0, -127) && b.sample(this, 64, 0, -127));
    require(a.emit(this, 0, 0, -127, this) == 256);
    require(b.emit(this, 64, 0, -127, this) == 256 + 64);
    require(tops == 512 && sides == 64 && points == (tops + sides) * 4);
    for (int i = 0; i < 100; i++)
      require(!a.sample(this, 0, 0, -127) && !b.sample(this, 64, 0, -127));
    east = MISSING;
    require(b.sample(this, 64, 0, -127) && b.emit(this, 64, 0, -127, this) == 0);
    east = -128;
    require(b.sample(this, 64, 0, -127));
    require(b.emit(this, 64, 0, -127, this) == 256);
    require(b.sample(this, 64, 0, -191) && b.emit(this, 64, 0, -191, this) == 0);
    System.out.println(
        "PIT adjacent tiles, normals, cached frames, removal, seam and descent passed");
  }

  public static void main(String[] args) {
    new PitMeshProbe().run();
  }
}
