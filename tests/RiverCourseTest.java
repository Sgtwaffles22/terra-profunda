package terra;

/** Check every rounded drop across the supported settings and reach counts. */
public final class RiverCourseTest {
  public static void main(String[] args) {
    int cases = 0;
    for (int runs = 0; runs < 3; runs++) {
      long seed = (long) runs << 33 | (long) runs << 22;
      for (int lift = 1; lift <= 144; lift++) {
        for (boolean fall : new boolean[] {true, false}) {
          int last = 0;
          for (int u = 103; u <= 284; u++) {
            int y = RiverCourse.coastalRise(seed, u, lift, fall);
            if (y < last
                || y > lift
                || (u <= 137 && y != 0)
                || (u >= 216 && y != lift)
                || (fall && u == 151 && y != last)
                || (y - last > 3 && (!fall || lift <= 110)))
              throw new AssertionError("coast " + u + " lift " + lift);
            last = y;
          }
          cases++;
        }
        int previous = 0;
        for (int a = 452; a <= 1400; a++) {
          int y = RiverCourse.alpineDrop(seed, a, lift);
          if (y < previous
              || y - previous > 1
              || (a <= 535 && y != 0)
              || (a >= 1028 && y != lift)
              || ((a == 649 || a == 902) && y != previous))
            throw new AssertionError("alpine " + a + " drop " + lift);
          previous = y;
        }
        cases++;
      }
    }
    System.out.println(cases + " monotone profiles, fixed endpoints and waterfall lips passed");
  }
}
