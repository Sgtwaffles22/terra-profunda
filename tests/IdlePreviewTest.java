import descenthorizons.RetrievalBudget;

/** Verify the faster retry only runs with all queues idle. */
public class IdlePreviewTest {
  private static void check(boolean value) {
    if (!value) throw new AssertionError("incorrect startup retry");
  }

  public static void main(String[] args) {
    var b = new RetrievalBudget();
    check(b.allow(1, 80, 64, 0, 0, 0, 0, true));
    check(!b.allow(250000000L, 80, 64, 0, 0, 0, 0, true));
    check(!b.allow(250000001L, 80, 64, 0, 0, 0, 0, false));
    check(!b.allow(250000001L, 80, 64, 0, 0, 0, 1, true));
    check(!b.allow(250000001L, 80, 64, 0, 1, 0, 0, true));
    check(!b.allow(250000001L, 80, 64, 1, 0, 0, 0, true));
    check(!b.allow(250000001L, 80, 64, 0, 0, 1, 0, true));
    check(b.allow(250000001L, 80, 64, 0, 0, 0, 0, true));
    b.submitted();
    check(b.hasRoom());
    b.submitted();
    check(!b.hasRoom());
    check(!b.allow(750000001L, 80, 64, 0, 0, 0, 2, true));
    check(b.allow(750000001L, 80, 64, 0, 0, 0, 1, false));
    System.out.println("Idle preview, queue pressure and submission limits passed");
  }
}
