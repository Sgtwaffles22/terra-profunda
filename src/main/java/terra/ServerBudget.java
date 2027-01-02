package terra;

/** Single writer on the tick thread, one volatile read by DH's queue. */
final class ServerBudget {
  private int slow, calm;
  private volatile int limit = Integer.MAX_VALUE;

  void pressure() {
    limit = 1;
    slow = calm = 0;
  }

  void sample(long ns) {
    if (ns >= 75_000_000L || (ns >= 45_000_000L && ++slow >= 2)) {
      pressure();
      return;
    }
    if (ns < 45_000_000L) slow = 0;
    if (ns >= 35_000_000L || limit == Integer.MAX_VALUE) {
      calm = 0;
    } else if (++calm >= 40) {
      limit = limit == 1 ? 2 : Integer.MAX_VALUE;
      calm = 0;
    }
  }

  void reset() { slow = calm = 0; limit = Integer.MAX_VALUE; }
  int limit() { return limit; }
}
