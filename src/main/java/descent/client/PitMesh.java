package descent.client;

import java.util.Arrays;

/** One 64-block tile and a one-cell apron. Build exposed faces only, including tile boundaries. */
final class PitMesh {
  static final int SIZE = 64,
      STEP = 4,
      N = SIZE / STEP,
      STRIDE = N + 2,
      MISSING = Integer.MIN_VALUE;

  interface Surface {
    // First free block above solid or liquid terrain. No loading missing chunks.
    int height(int x, int z);

    int color(int x, int y, int z);
  }

  interface Sink {
    void point(int x, int y, int z, int color);
  }

  private int[] heights = new int[STRIDE * STRIDE], pending = heights.clone();
  private int[] colors = heights.clone(), nextColors = heights.clone();

  // Include the apron in the same pass. The renderer keeps just the last loaded chunk, so
  // finish all of its height and colour queries before moving on to the next chunk.
  private static int chunkEnd(int origin, int cell) {
    int local = (origin + cell * STEP + 2) & 15;
    return Math.min(N + 1, cell + 1 + (15 - local) / STEP);
  }

  boolean sample(Surface world, int startX, int startZ, int ceiling) {
    for (int z0 = -1, z1; z0 <= N; z0 = z1) {
      z1 = chunkEnd(startZ, z0);
      for (int x0 = -1, x1; x0 <= N; x0 = x1) {
        x1 = chunkEnd(startX, x0);
        for (int z = z0; z < z1; z++) {
          int pz = startZ + z * STEP + 2;
          int i = (z + 1) * STRIDE + x0 + 1;
          for (int x = x0; x < x1; x++, i++) {
            int px = startX + x * STEP + 2;
            int h = world.height(px, pz);
            pending[i] = Math.min(h, ceiling);
            nextColors[i] = h != MISSING && h < ceiling ? world.color(px, h - 1, pz) : 0;
          }
        }
      }
    }
    if (Arrays.equals(heights, pending) && Arrays.equals(colors, nextColors)) return false;
    int[] a = heights;
    heights = pending;
    pending = a;
    a = colors;
    colors = nextColors;
    nextColors = a;
    return true;
  }

  private static int shade(int color, int factor) {
    int rb = (((color & 0xff00ff) * factor) >>> 8) & 0xff00ff;
    int g = (((color & 0xff00) * factor) >>> 8) & 0xff00;
    return 0xff000000 | rb | g;
  }

  int emit(Surface world, int startX, int startZ, int ceiling, Sink out) {
    int count = 0;
    for (int j = 0; j < N; j++)
      for (int i = 0; i < N; i++) {
        int k = (j + 1) * STRIDE + i + 1, y = heights[k];
        if (y == MISSING || y >= ceiling) continue;
        int x = i * STEP, z = j * STEP, u = x + STEP, v = z + STEP;
        int west = heights[k - 1],
            east = heights[k + 1],
            north = heights[k - STRIDE],
            south = heights[k + STRIDE];
        int c = shade(colors[k], north == MISSING || north == y ? 224 : north < y ? 192 : 248);
        out.point(x, y, z, c);
        out.point(x, y, v, c);
        out.point(u, y, v, c);
        out.point(u, y, z, c);
        count++;
        // The lower cell owns the shared wall. Face it toward the open space.
        int wx = startX + x + 2, wz = startZ + z + 2;
        count += wall(world, out, u, z, u, v, y, east, wx + STEP, wz, 165);
        count += wall(world, out, x, v, x, z, y, west, wx - STEP, wz, 155);
        count += wall(world, out, x, z, u, z, y, north, wx, wz - STEP, 184);
        count += wall(world, out, u, v, x, v, y, south, wx, wz + STEP, 197);
      }
    return count;
  }

  private static int wall(
      Surface world,
      Sink out,
      int x,
      int z,
      int u,
      int v,
      int low,
      int top,
      int wx,
      int wz,
      int light) {
    int n = 0;
    for (int y = low; y < top; ) {
      int end = Math.min(y + 32, top);
      int c = shade(world.color(wx, (y + end - 1) >> 1, wz), light);
      out.point(x, y, z, c);
      out.point(u, y, v, c);
      out.point(u, end, v, c);
      out.point(x, end, z, c);
      y = end;
      n++;
    }
    return n;
  }
}
