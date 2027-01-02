import terra.HorizonProgress;
import terra.LocalLoad;

public class LocalLoadTest {
  static void expect(boolean a) {
    if (!a) throw new AssertionError();
  }

  public static void main(String[] args) {
    var load = new LocalLoad();
    for (int i = 0; i < 2; i++) load.sample(89, 100, true, 0);
    expect(!load.limited());
    load.sample(85, 100, true, 0);
    expect(load.lowMemory());
    for (int i = 0; i < 10; i++) load.sample(80, 100, true, 0);
    expect(load.limited());
    for (int i = 0; i < 4; i++) load.sample(70, 100, true, 0);
    expect(!load.limited());
    load.sample(95, 100, true, 0);
    expect(load.limited());
    for (int cycle = 0; cycle < 100; cycle++) {
      load.sample(94, 100, true, 0);
      for (int i = 0; i < 19; i++) load.sample(80, 100, true, 0);
      for (int i = 0; i < 100; i++) load.tick(0);
      expect(load.lowMemory());
      load.sample(81, 100, true, 0);
      for (int i = 0; i < 19; i++) load.sample(77, 100, true, 0);
      expect(load.lowMemory());
      load.sample(80, 100, true, 0);
      expect(!load.limited());
    }
    load.tick(16);
    load.sample(95, 100, false, 1);
    for (int i = 0; i < 19; i++) load.sample(79, 100, false, 1);
    load.sample(-1, 0, false, 1);
    load.sample(79, 100, false, 1);
    expect(load.lowMemory());
    for (int i = 0; i < 4; i++) load.sample(74, 100, false, 1);
    expect(!load.lowMemory() && load.limited());
    load.reset();
    load.tick(160 * 160);
    load.sample(50, 100, false, 1);
    expect(load.limited());
    for (int i = 0; i < 150; i++) load.tick(0);
    expect(load.limited());
    for (int i = 0; i < 3; i++) load.sample(50, 100, true, 0);
    expect(!load.limited());
    load.tick(4);
    load.sample(50, 100, true, 3);
    expect(load.limited());
    for (int i = 0; i < 200; i++) load.tick(0);
    expect(!load.limited());
    var world = new Object();
    HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, true, false, true);
    expect(HorizonProgress.defer(1) && !HorizonProgress.defer(0) && !HorizonProgress.ready());
    HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, false, false, false);
    expect(
        HorizonProgress.ready()
            && !HorizonProgress.defer(1)
            && HorizonProgress.previewRadius() == 256);
    HorizonProgress.reset();
    expect(!HorizonProgress.constrained());
    System.out.println("Heap, local coverage, recovery and queue limits passed");
  }
}
