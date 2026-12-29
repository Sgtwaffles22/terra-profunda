import descenthorizons.Heights;

/** A hit at the dimension floor must stay distinct from an uncomputed height. */
public final class CheckSurface {
  public static void main(String[] args) {
    Object level = new Object(), state = new Object();
    for (int min : new int[] {-2032, -2000, -64}) {
      var cache = Heights.shared(level, state, min, 320, false);
      if (cache.get(-4, 19) != Heights.MISS) throw new AssertionError("inherited a different floor");
      for (int y : new int[] {320, 63, 0, -1, min + 1, min}) {
        cache.put(-4, 19, y);
        if (Heights.shared(level, state, min, 320, false).get(-4, 19) != y)
          throw new AssertionError("changed height " + y);
      }
      if (Heights.shared(level, state, 0, 320, false).get(-4, 19) != Heights.MISS)
        throw new AssertionError("reused full-depth height in a different scan range");
    }
    System.out.println("DH height cache preserved negative heights and independent scan ranges");
  }
}
