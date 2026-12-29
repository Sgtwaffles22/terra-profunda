import descenthorizons.Fields;
import descenthorizons.Heights;
import java.util.*;
import java.util.concurrent.*;

public final class Check {
  static void check(boolean condition) {
    if (!condition) throw new AssertionError();
  }

  public static void main(String[] args) throws Exception {
    Object level = new Object(), state = new Object();
    var entry = Heights.shared(level, state, 0, 320, true);
    check(entry == Heights.shared(level, state, 0, 320, true));
    check(entry != Heights.shared(level, state, 0, 320, false));
    check(entry != Heights.shared(level, new Object(), 0, 320, true));
    check(entry != Heights.shared(new Object(), state, 0, 320, true));
    check(descent.DistantWork.lead(1, 0).x() == 48);
    check(descent.DistantWork.lead(0, -0.2).z() == -20);
    check(descent.DistantWork.lead(1000, 0).x() == 0);
    check(descent.DistantWork.budget(4, 16, false).threads() == 6);
    check(descent.DistantWork.budget(2, 4, false).threads() == 2);
    check(descent.DistantWork.budget(3, 16, true).runtime() == .35);
    var table = new Heights();
    check(table.get(0, 0) == Heights.MISS);
    for (int x : new int[] {-30000000, -1, 0, 1, 30000000})
      for (int z : new int[] {-30000000, -1, 0, 1, 30000000})
        for (int y : new int[] {-2032, -1777, 0, 63, 320}) {
          table.put(x, z, y);
          check(table.get(x, z) == y);
          check(table.get(x + 67108864, z) == Heights.MISS);
        }
    table.put(7, 8, 3000);
    check(table.get(7, 8) == Heights.MISS);
    var climate = new Object();
    var source = new Object();
    Fields.forSampler(climate).bed.put(0, 0, 1);
    Fields.forSampler(climate).forSource(source).put(0, 0, -1234);
    check(Fields.forSampler(climate).forSource(source).get(0, 0) == -1234);
    check(Fields.forSampler(climate).forSource(new Object()).get(0, 0) == Fields.Grid.MISS);
    check(Fields.forSampler(new Object()).bed.get(0, 0) == Fields.Grid.MISS);
    var shared = new Heights();
    try (var pool = Executors.newFixedThreadPool(4)) {
      var tasks = new ArrayList<Future<?>>();
      for (int worker = 0; worker < 4; worker++) {
        int id = worker;
        tasks.add(
            pool.submit(
                () -> {
                  var grid = Fields.forSampler(climate).forSource(source);
                  grid.put(0, 0, id);
                  var random = new Random(id);
                  for (int i = 0; i < 250000; i++) {
                    int x = random.nextInt(-30000000, 30000001),
                        z = random.nextInt(-30000000, 30000001);
                    int y = Math.floorMod(x * 17 + z, 2352) - 2032;
                    shared.put(x, z, y);
                    int v = shared.get(x, z);
                    check(v == Heights.MISS || v == y);
                    check(grid.get(0, 0) == id);
                  }
                }));
      }
      for (var task : tasks) task.get();
    }
    System.out.println(
        "PASS height bounds, collisions, sampler and source changes, four worker threads");
  }
}
