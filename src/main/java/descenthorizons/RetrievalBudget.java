package descenthorizons;

/**
 * DH 3.5.0 counts render sections waiting for parents as if they were already in the executor.
 * Permit a bounded pass when that backlog alone would leave the generation queue idle. The tree
 * owns the budget until it submits its one queue worker. The worker owns it until it clears
 * queueThreadRunningRef, including retries within the same pass.
 */
public final class RetrievalBudget {
  private static final int LIMIT = 2;
  private static final long INTERVAL = 500_000_000L;
  private boolean paced;
  private long last;
  private boolean preview;
  private int remaining = -1;

  public void normal() {
    remaining = -1;
    preview = false;
  }

  public boolean allow(
      long now, int waiting, int threshold, int render, int io, int propagation, int pending) {
    return allow(now, waiting, threshold, render, io, propagation, pending, false);
  }

  public boolean allow(
      long now, int waiting, int threshold, int render, int io, int propagation, int pending,
      boolean idlePreview) {
    // Only accelerate an empty first pass. Never raise the outstanding limit.
    long interval = idlePreview && pending == 0 && render == 0 && io == 0 && propagation == 0
        ? INTERVAL / 2 : INTERVAL;
    if (threshold < 1
        || waiting <= 0
        || render >= threshold
        || io >= threshold
        || propagation >= threshold
        || pending >= LIMIT
        || waiting < threshold - render
        || (paced && now - last < interval)) return false;
    last = now;
    paced = true;
    preview = false;
    remaining = LIMIT - pending;
    return true;
  }

  /** A render-limited pass is already paced. Narrow it further if updates are backed up. */
  public boolean reserve(long now, int pending) {
    if (pending >= LIMIT || !hasRoom()) return false;
    if (remaining < 0) {
      if (paced && now - last < INTERVAL) return false;
      paced = true;
      last = now;
    }
    preview = true;
    remaining = 1;
    return true;
  }

  public boolean previewOnly() {
    return preview;
  }

  public boolean hasRoom() {
    return remaining != 0;
  }

  public void submitted() {
    if (remaining > 0) --remaining;
  }
}
