import descent.HorizonProgress;

/** Exercise the coverage ratios observed on the frozen-ocean test flight. */
public class GapTest {
  static void tick(Object world, boolean paused, boolean busy) {
    HorizonProgress.tick(world,0,0,0,0,0,12,256,busy,paused);
  }

  static void check(boolean b) {
    if (!b) throw new AssertionError(HorizonProgress.stats());
  }

  public static void main(String[] args) {
    var world = new Object();
    tick(world,false,false);
    HorizonProgress.tile(world,true,-64,-64,128,(x,z) -> x >= 10 || z < 16 || z >= 48 || x < 1);
    for (int i=0; i<100; ++i) tick(world,false,false);
    check(HorizonProgress.spreading());
    // Recreate a gap of roughly 25% of the near ring.
    world = new Object();
    tick(world,false,false);
    HorizonProgress.tile(world,true,-64,-64,128,
        (x,z) -> x < 16 || x >= 23 || z < 16 || z >= 48);
    for (int i=0; i<100; ++i) tick(world,false,false);
    check(HorizonProgress.view().previewFirst());
    for (int i=0; i<400; ++i) tick(world,true,false);
    check(!HorizonProgress.canPreview(0));
    for (int i=0; i<70; ++i) tick(world,false,false);
    check(!HorizonProgress.view().previewFirst());
    for (int i=0; i<600; ++i) tick(world,false,false);
    check(!HorizonProgress.ready() && HorizonProgress.canPreview(0) && !HorizonProgress.canPreview(1));
    tick(world,false,true);
    check(!HorizonProgress.canPreview(0));
    System.out.println("Near-gap grace, timeout, pause, pressure and single idle preview passed");
  }
}
