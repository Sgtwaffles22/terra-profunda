package testmod;

import static testmod.Probe.require;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;

final class RuntimeBenchmark {
  static void run(ServerLevel level) {
    try {
      LightProbe.run(level);
      server(level);
    } catch (ReflectiveOperationException ex) {
      throw new AssertionError(ex);
    }
  }

  private static void report(String name, long[] times) {
    Arrays.sort(times);
    System.out.printf(
        Locale.ROOT,
        "PROBE %s median %.3f ms p95 %.3f ms%n",
        name,
        (times[times.length / 2] + times[times.length / 2 - 1]) / 2e6,
        times[(times.length * 95 - 1) / 100] / 1e6);
  }

  private static void server(ServerLevel level) throws ReflectiveOperationException {
    boolean create = ModList.get().isLoaded("create");
    var motor =
        create
            ? BuiltInRegistries.BLOCK
                .get(ResourceLocation.parse("create:creative_motor"))
                .defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST)
            : Blocks.BARREL.defaultBlockState();
    var shaft =
        create
            ? BuiltInRegistries.BLOCK
                .get(ResourceLocation.parse("create:shaft"))
                .defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X)
            : Blocks.BARREL.defaultBlockState();
    var positions = new ArrayList<BlockPos>();
    for (int z = -1; z < 1; z++) for (int x = -4; x < 4; x++) level.setChunkForced(x, z, true);
    // Forced tickets complete asynchronously. During GameTest startup there is no
    // normal server loop to drain the pending tasks for the motor chunks.
    var chunks = level.getChunkSource();
    long deadline = System.nanoTime() + 30_000_000_000L;
    for (int z = -1; z < 1; z++)
      for (int x = -4; x < 4; x++) {
        long key = net.minecraft.world.level.ChunkPos.asLong(x, z);
        while (!chunks.isPositionTicking(key)) {
          require(System.nanoTime() < deadline, "factory chunk did not start ticking");
          if (!chunks.pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(100_000L);
        }
      }
    var motors = new ArrayList<BlockPos>();
    for (int j = 0; j < 12; j++)
      for (int z = -1; z < 1; z++) {
        var p = new BlockPos(-62, -1100 - 2 * j, 16 * z + 4);
        for (int i = 1; i <= 124; i++) level.setBlock(p.east(i), shaft, 3);
        level.setBlock(p, motor, 3);
        motors.add(p);
        for (int x = -4; x < 4; x++) positions.add(new BlockPos(16 * x + 10, p.getY(), p.getZ()));
      }
    long[] ticks = new long[200], reads = new long[200];
    int hits = 0;
    for (int i = -100; i < ticks.length; i++) {
      long start = System.nanoTime();
      level.tick(() -> false);
      long end = System.nanoTime();
      if (i < 0) continue;
      ticks[i] = end - start;
      for (int pass = 0; pass < 32; pass++)
        for (var p : positions) if (level.getBlockEntity(p) != null) hits++;
      reads[i] = System.nanoTime() - end;
    }
    require(hits == ticks.length * 32 * positions.size(), "missing block entity");
    if (create) {
      int spinning = 0;
      for (var pos : positions) {
        var be = level.getBlockEntity(pos);
        if ((float) be.getClass().getMethod("getSpeed").invoke(be) != 0) spinning++;
      }
      require(spinning == positions.size(), "powered shafts " + spinning);
      System.out.println("PROBE rotating Create shaft samples " + spinning);
      var networks = new ArrayList<Object>();
      for (var pos : motors) {
        var be = level.getBlockEntity(pos);
        networks.add(be.getClass().getMethod("getOrCreateNetwork").invoke(be));
      }
      var stress = networks.getFirst().getClass().getMethod("calculateStress");
      long[] actual = new long[200];
      float check = 0;
      for (int i = -100; i < actual.length; i++) {
        long start = System.nanoTime();
        for (var network : networks) check += (float) stress.invoke(network);
        if (i >= 0) actual[i] = System.nanoTime() - start;
      }
      require(Float.isFinite(check), "invalid Create stress");
      report("24 Create network stress scans", actual);
      // In dedicated mode, measure the running factory again after extended
      // warm-up. Keep the artificial reads and stress scans out of this loop.
      long[] steady = new long[5000];
      for (int i = -1000; i < steady.length; i++) {
        long start = System.nanoTime();
        level.tick(() -> false);
        if (i >= 0) steady[i] = System.nanoTime() - start;
      }
      report("5000 consecutive factory ticks", steady);
      for (var pos : positions) {
        var be = level.getBlockEntity(pos);
        require((float) be.getClass().getMethod("getSpeed").invoke(be) != 0, "stopped shaft");
      }
    }
    report("Overworld tick", ticks);
    report("6144 interleaved block entity reads", reads);
    var sample = positions.getFirst();
    var original = level.getBlockEntity(sample);
    level.setBlock(sample, Blocks.AIR.defaultBlockState(), 3);
    require(level.getBlockEntity(sample) == null, "stale removed machine");
    level.setBlock(sample, shaft, 3);
    require(
        level.getBlockEntity(sample) != null && level.getBlockEntity(sample) != original,
        "stale replacement");
  }
}
