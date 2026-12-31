import descenthorizons.RetrievalBudget;

/** Simulate the first native pass after pressure, including rapid reversals and nanoTime wrap. */
public final class RecoveryTest {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError("preview recovery");
  }

  static void clear(RetrievalBudget b) {
    b.normal();
    check(!b.previewOnly());
    for (int i = 0; i < 128; ++i) {
      check(b.hasRoom());
      b.submitted();
    }
  }

  public static void main(String[] args) {
    var b = new RetrievalBudget();
    long t = Long.MAX_VALUE - 120_000_000L;
    check(b.reserve(t, 0));
    check(b.previewOnly() && b.hasRoom());
    // A refused future does not call submitted().
    check(b.hasRoom());
    b.submitted();
    check(!b.hasRoom());
    clear(b);
    check(!b.reserve(t + 499_999_999L, 0));
    check(!b.reserve(t + 500_000_000L, 2));
    check(b.reserve(t + 500_000_000L, 0));
    b.submitted();
    clear(b);
    for (int cycle = 1; cycle <= 100; ++cycle) {
      long now = t + 500_000_000L + cycle * 500_000_000L;
      check(!b.allow(now - 1, 500, 25, 4, 0, 0, 1));
      check(b.allow(now, 500, 25, 4, 0, 0, 1));
      b.submitted();
      check(!b.hasRoom());
      clear(b);
      check(!b.allow(now, 500, 25, 4, 0, 0, 2));
    }
    System.out.println("100 immediate recoveries, pressure re-entry, cooldown and rollover passed");
  }
}
