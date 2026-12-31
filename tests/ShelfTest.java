package descent;

/** Compile alongside Shelf.java, then run descent.ShelfTest. */
public final class ShelfTest {
  private static int height(int h, int w, int e, int n, int s) {
    return Shelf.smooth(h, -1028, w, e, n, s, w, e, n, s);
  }

  public static void main(String[] args) {
    if (height(-1028, -900, -1028, -1028, -1028) != -1028
        || height(-1728, -1028, -1028, -1028, -1028) != -1728
        || height(14, -45, -50, -35, -130) != 14
        || height(-400, -400, -400, -400, -400) != -400
        || height(-400, -360, -440, -370, -430) != -400
        || height(-100, -600, -600, -600, -600) > -576
        || height(-100, -600, -600, -100, -100) <= -576) throw new AssertionError("shelf profile");
    if (Shelf.blend(-120,-120,-1028,-600,-600,-600,-600,-600,-600,-600,-600)>-552
        || Shelf.blend(-400,-400,-1028,-300,-500,-400,-400,-325,-475,-325,-475)!=-400
        || Shelf.blend(-100,-100,-1028,-600,-600,-600,-600,-100,-600,-600,-100)<=-552)
      throw new AssertionError("broad pillar, planar slope or diagonal ridge");
    System.out.println(
        "Preserved flat floors, trench, coast and planar slope. Lowered isolated peak.");
  }
}
