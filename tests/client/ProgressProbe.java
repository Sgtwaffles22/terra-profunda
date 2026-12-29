import descent.HorizonProgress;
import descenthorizons.RetrievalBudget;

public final class ProgressProbe {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError(HorizonProgress.stats());
  }

  public static void main(String[] args) {
    Object level = new Object(), client = new Object();
    check(HorizonProgress.progress() == 1 && !HorizonProgress.stationary());
    HorizonProgress.tick(level, -1, 0, 90, 0, 0, 12, 256, false, false);
    HorizonProgress.client(client);
    check(HorizonProgress.owns(level) && !HorizonProgress.owns(client) && HorizonProgress.ready());
    check(HorizonProgress.view().forwardX() < -.999 && HorizonProgress.view().previewFirst());
    HorizonProgress.tile(new Object(), true, -64, -64, 128, (x, z) -> true);
    HorizonProgress.tile(client, false, -64, -64, 128, (x, z) -> false);
    check(HorizonProgress.covered() == 0);
    for (int count = 0; count < 2; ++count)
      HorizonProgress.tile(client, false, -65, -64, 128, (x, z) -> x < 32);
    check(HorizonProgress.covered() == 64 * 128 - 14 * 29);
    HorizonProgress.tile(level, true, -65, -64, 256, (x, z) -> true);
    check(HorizonProgress.covered() == 15800 && !HorizonProgress.stats().contains(" 0.0 jobs"));
    for (int tick = 0; tick < 10000; ++tick)
      HorizonProgress.tick(level, -1, 0, 0, 0, 0, 12, 256, false, true);
    check(HorizonProgress.view().previewFirst() && !HorizonProgress.ready());
    for (int tick = 0; tick <= 300; ++tick)
      HorizonProgress.tick(level, -1, 0, 0, 0, 0, 12, 256, false, false);
    check(HorizonProgress.progress() == .5 && HorizonProgress.stationary());
    HorizonProgress.tick(level, -1, 0, 0, 1, 0, 12, 256, false, false);
    check(!HorizonProgress.stationary() && HorizonProgress.view().forwardX() > .8);
    HorizonProgress.tick(level, -1, 0, 0, 0, 0, 12, 256, true, false);
    check(!HorizonProgress.ready());
    // Coverage outside radius 32 alone cannot release detail with a gap next to the player.
    HorizonProgress.tick(client, 0, 0, 0, 0, 0, 12, 256, false, false);
    for (int x = -64; x <= 64; x++)
      for (int z = -64; z <= 64; z++) {
        int distance = Math.max(Math.abs(x), Math.abs(z));
        if (distance > 32 || (distance > 14 && x < 0))
          HorizonProgress.tile(client, true, x, z, 1, (a, b) -> true);
      }
    HorizonProgress.tick(client, 0, 0, 0, 0, 0, 12, 256, false, false);
    check(HorizonProgress.covered() > 15800 * .85 && HorizonProgress.view().previewFirst());
    // Moving far resets observations while keeping the same session deadline.
    HorizonProgress.tick(client, -16000, 0, 0, 0, 0, 12, 256, false, false);
    check(HorizonProgress.covered() == 0);
    for (int tick = 3; tick < 9599; tick++)
      HorizonProgress.tick(client, -16000, 0, 0, 0, 0, 12, 256, false, false);
    check(HorizonProgress.view().previewFirst());
    HorizonProgress.tick(client, -16000, 0, 0, 0, 0, 12, 256, false, false);
    check(!HorizonProgress.view().previewFirst() && HorizonProgress.progress() == 0);
    for (int tick = 0; tick < 600; tick++)
      HorizonProgress.tick(client, 0, 0, 0, 0, 0, 10, 256, false, false);
    check(HorizonProgress.progress() == 1 && !HorizonProgress.ready());
    HorizonProgress.tick(level, 0, 0, 0, 0, 0, 12, 24, false, false);
    HorizonProgress.tile(level, true, -32, -32, 64, (x, z) -> true);
    HorizonProgress.tick(level, 0, 0, 0, 0, 0, 12, 24, false, false);
    check(HorizonProgress.covered() == 49*49 - 29*29 && !HorizonProgress.view().previewFirst());
    HorizonProgress.tick(client, 0, 0, 0, 0, 0, 12, 12, false, false);
    check(!HorizonProgress.view().previewFirst() && HorizonProgress.stats().contains("100%"));
    HorizonProgress.reset();
    check(HorizonProgress.stats().isEmpty() && !HorizonProgress.owns(level));
    var b = new RetrievalBudget();
    check(!b.reserve(0, 2));
    check(b.reserve(0, 0) && b.previewOnly());
    b.submitted();
    check(!b.hasRoom());
    b.normal();
    check(!b.reserve(499_999_999L, 0));
    check(b.allow(500_000_000L, 100, 25, 0, 0, 0, 0));
    check(b.reserve(500_000_001L, 0));
    b.submitted();
    check(!b.hasRoom());
    b.normal();
    check(b.hasRoom() && !b.previewOnly());
    System.out.println("DH startup coverage, stats, camera, fallback, permits and reset passed");
  }
}
