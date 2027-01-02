package terra;

/** Check spring-to-fork connectivity on both banks at every integer section. */
public final class ErosionTest {
  public static void main(String[] args) {
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
    for (int seed = -16; seed < 16; seed++) {
      for (int length : new int[] {30, 112}) {
        int reach = length == 30 ? 12 : 33;
        int lo = -40, hi = 40;
        for (int run = 0; run <= length; run++) {
          int first = 41, last = -41;
          for (int v = -40; v <= 40; v++)
            if (HighlandErosion.feeder(seed, run, v, length, reach) < 0) {
              first = Math.min(first, v);
              last = v;
            }
          if (first > last || first > hi || last < lo)
            throw new AssertionError("disconnected spring");
          if (run == length && (first > 0 || last < 0))
            throw new AssertionError("missed receiving stream");
          lo = first;
          hi = last;
        }
      }
      for (int peak : new int[] {256, 500})
        for (int y = 63; y <= peak; y++) {
          double h = HighlandErosion.shape(seed, -197, y, y + 47, y, peak, 1.35);
          if (!Double.isFinite(h) || h < 63 || h > peak || ((y <= 68 || y == peak) && h != y))
            throw new AssertionError("height outside envelope");
          if (HighlandErosion.shape(seed, -197, y, y + 47, y, peak, 0) != y)
            throw new AssertionError("zero intensity");
        }
    }
    System.out.println("64 feeder paths and height envelopes passed");
  }
}
