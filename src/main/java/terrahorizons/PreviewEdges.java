package terrahorizons;

import java.util.Arrays;

/** A render-only 64-block grid around the camera. No chunk, world or mesh references. */
public final class PreviewEdges {
  private static final int R = 8, N = R * 2 + 1;
  private final byte[] cells = new byte[N * N];
  private final int[] queue = new int[N * N];
  private int left, north, count;

  public void begin(int x, int z, int radius) {
    left = (x >> 6) - R;
    north = (z >> 6) - R;
    Arrays.fill(cells, (byte) 0);
    count = 0;
    // Treat only the inner half of Minecraft's normal view as dependable after a teleport.
    int reach = Math.min(192, radius * 8);
    for (int i = ((x - reach) >> 6) - left; i <= ((x + reach) >> 6) - left; i++)
      for (int j = ((z - reach) >> 6) - north; j <= ((z + reach) >> 6) - north; j++)
        mark(i + N * j);
  }

  private void mark(int index) {
    cells[index] = 2;
    queue[count++] = index;
  }

  public void add(int x, int z, int width) {
    int u = (x >> 6) - left, v = (z >> 6) - north, w = width >> 6;
    for (int j = Math.max(0, v); j < Math.min(N, v + w); j++)
      for (int i = Math.max(0, u); i < Math.min(N, u + w); i++)
        if (cells[i + N * j] == 0) cells[i + N * j] = 1;
  }

  public void connect() {
    for (int head = 0; head < count; head++) {
      int i = queue[head];
      if (i % N > 0 && cells[i - 1] == 1) mark(i - 1);
      if (i % N < N - 1 && cells[i + 1] == 1) mark(i + 1);
      if (i >= N && cells[i - N] == 1) mark(i - N);
      if (i < N * (N - 1) && cells[i + N] == 1) mark(i + N);
    }
  }

  public boolean visible(int x, int z, int width) {
    int u = (x >> 6) - left, v = (z >> 6) - north, w = width >> 6;
    return u < 0 || v < 0 || u + w > N || v + w > N || cells[u + N * v] == 2;
  }
}
