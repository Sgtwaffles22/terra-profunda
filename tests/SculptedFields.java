package terra;

/** Exercise the full weather and stratum ranges independently of the biome sampler. */
public final class SculptedFields {
  public static void main(String[] args) {
    for (int w = -16; w <= 16; w++) {
      for (int s = -16; s <= 16; s++) {
        double last = 0;
        for (int step = 0; step <= 1024; step++) {
          double t = step / 1024.0;
          double h = SculptedEarth.ledges(t, w / 16.0, s / 16.0);
          if (!(h >= last && h <= 1) || ((step == 0 || step == 1024) && h != t)) {
            throw new AssertionError("Shelf reversal or shifted floor at " + w + "," + s + "," + t);
          }
          last = h;
        }
      }
    }
    System.out.println("1089 shelf and trench ramps monotone with fixed endpoints");
  }
}
