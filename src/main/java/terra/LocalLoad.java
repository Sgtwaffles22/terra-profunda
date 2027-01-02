package terra;

/** Client-thread feedback for adaptive, single-player DH generation. */
public final class LocalLoad {
  private int hot, cool, stable, settled, travel;
  private boolean heap, loading;

  public void reset() {
    hot = cool = stable = settled = travel = 0;
    heap = loading = false;
  }

  public boolean limited() {
    return heap || loading;
  }

  public boolean lowMemory() {
    return heap;
  }

  // Ticks after movement are important. A player can already be stationary
  // while the integrated server is still loading the destination.
  public void tick(double horizontalSquared) {
    if (horizontalSquared >= 1) travel = 200;
    else if (travel > 0 && --travel == 0) {
      loading = false;
      settled = 0;
    }
  }

  public boolean checkChunks() {
    return travel > 0;
  }

  // Sample twice per second. Ignore isolated allocation bursts. Avoid
  // oscillations while the heap is between the entry and exit thresholds.
  public void sample(long used, long max, boolean centerLoaded, int missing) {
    if (max > 0 && used >= 0 && used <= max) {
      double ratio = (double) used / max;
      hot = ratio >= .85 ? Math.min(3, hot + 1) : 0;
      cool = ratio <= .74 ? Math.min(4, cool + 1) : 0;
      // Extra movement samples only run while unrestricted. A healthy
      // post-GC plateau gets a second, slower exit after 20 regular samples.
      stable = heap && ratio <= .80 ? Math.min(20, stable + 1) : 0;
      if (hot == 3 || ratio >= .94) heap = true;
      else if (cool == 4 || stable == 20) heap = false;
    } else {
      hot = cool = stable = 0;
    }

    if (travel == 0) return;
    if (!centerLoaded || missing >= 3) {
      loading = true;
      settled = 0;
    } else if (missing == 0 && ++settled >= 3) {
      loading = false;
      settled = 0;
    } else if (missing != 0) settled = 0;
  }
}
