import descent.DistantWork;
import descent.HorizonProgress;
import java.util.BitSet;
import java.util.Random;

/** Run with the terrain JAR on the classpath. No running client required. */
public class TravelTest {
  private static void check(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  public static void main(String[] args) {
    var lag = new DistantWork.TickPressure();
    lag.begin(1);
    check(!lag.busy(100_000_000L) && lag.busy(100_000_001L));
    lag.end(120_000_000L);
    check(lag.busy(369_999_999L) && !lag.busy(370_000_000L));
    lag.begin(Long.MAX_VALUE - 50_000_000L);
    check(lag.busy(Long.MIN_VALUE + 60_000_000L));
    lag.reset();
    check(!lag.busy(2));
    for (int i = 1; i <= 3; i++) {
      lag.begin(i*50_000_000L);
      lag.end(i*50_000_000L+35_000_000L);
      check(lag.easeDetail(i*50_000_000L+35_000_000L)==(i==3));
    }
    check(!lag.busy(186_000_000L));
    check(lag.easeDetail(2_184_999_999L) && !lag.easeDetail(2_185_000_000L));
    lag.reset();
    check(!lag.easeDetail(186_000_000L));
    lag.begin(1);
    check(!lag.spike(75_000_000L) && lag.spike(75_000_001L));
    lag.end(75_000_001L);
    check(lag.spike(1_575_000_000L) && !lag.spike(1_575_000_001L));
    lag.reset();
    for (int i = 0; i < 4; i++) {
      long start = Long.MAX_VALUE - 301_000_000L + i * 100_000_000L;
      lag.begin(start);
      lag.end(start + (i == 1 ? 10_000_000L : 50_000_000L));
      check(lag.spike(start + 52_000_000L) == (i == 3));
    }
    lag.reset();
    check(!lag.spike(Long.MIN_VALUE + 55_000_000L));
    System.out.println("Long tick, consecutive misses, reset, rollover and cooldown passed");
    var travel = new DistantWork.TravelPressure();
    for (int i = 0; i < 5; i++) check(!travel.tick(true, false, false, 1.1));
    check(travel.tick(true, false, false, 1.1));
    check(travel.tick(true, false, false, 10000));
    for (int i = 0; i < 200; i++) check(travel.tick(true, true, false, 0));
    for (int i = 0; i < 119; i++) check(travel.tick(true, false, false, 0));
    check(!travel.tick(true, false, false, 0));
    check(travel.tick(true, false, true, 0));
    check(!travel.tick(false, false, true, 10000));
    check(!travel.tick(true, false, false, 0));
    var world = new Object();
    var seen = new BitSet();
    var random = new Random(413);
    HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, false, false);
    for (int i = 0; i < 500; i++) {
      int x = random.nextInt(200) - 110, z = random.nextInt(200) - 110;
      int width = 1 << random.nextInt(8);
      int salt = i;
      HorizonProgress.tile(world, true, x, z, width, (a, b) -> ((a + b + salt) & 7) == 0);
      for (int u = Math.max(-64, x); u < Math.min(65, x + width); u++)
        for (int v = Math.max(-64, z); v < Math.min(65, z + width); v++) {
          if (Math.max(Math.abs(u), Math.abs(v)) <= 14) continue;
          int a = ((u - x) * 64 + 32) / width, b = ((v - z) * 64 + 32) / width;
          if (((a + b + i) & 7) == 0) seen.set((u + 64) * 129 + v + 64);
        }
      check(HorizonProgress.covered() == seen.cardinality());
    }
    HorizonProgress.tile(world, true, -64, -64, 256, (x, z) -> true);
    for (int i = 0; i <= 600; i++)
      HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, false, false);
    check(HorizonProgress.progress() == 1 && HorizonProgress.edgeRadius() == 256);
    HorizonProgress.tick(world, 5000, 0, 0, 5000, 0, 12, 256, true, false);
    check(HorizonProgress.edgeRadius() == 0);
    check(HorizonProgress.arriving() && !HorizonProgress.view().previewFirst());
    for (int i = 0; i < 200; i++)
      HorizonProgress.tick(world, 5000, 0, 0, 0, 0, 12, 256, false, true);
    check(HorizonProgress.arriving() && HorizonProgress.progress() == 0);
    for (int i = 1; i <= 160; i++) {
      HorizonProgress.tick(world, 5000, 0, 0, 0, 0, 12, 256, i < 120, false);
      check(HorizonProgress.arriving() == (i < 40));
      check(Math.abs(HorizonProgress.progress() - Math.min(1., Math.max(0., (i - 40 + Math.max(0, i - 119)) / 120.))) < 1e-9);
    }
    HorizonProgress.tick(world, 0, 0, 0, -5000, 0, 12, 256, false, false);
    check(!HorizonProgress.arriving() && HorizonProgress.progress() == 1);
    HorizonProgress.tick(world, 2, 0, 0, 2, 0, 12, 256, true, false);
    check(!HorizonProgress.defer(1) && HorizonProgress.defer(2));
    HorizonProgress.tick(world, 5000, 0, 0, 4998, 0, 12, 256, true, false);
    check(HorizonProgress.defer(1) && !HorizonProgress.defer(0));
    for (int i = 1; i <= 100; i++)
      HorizonProgress.tick(world, 5000, 0, 0, 0, 0, 12, 256, false, false);
    check(HorizonProgress.progress() == 1 && !HorizonProgress.defer(2));
    HorizonProgress.reset();
    System.out.println(
        "Travel pressure, pause, recovery and 500 overlapping coverage checks passed");
  }
}
