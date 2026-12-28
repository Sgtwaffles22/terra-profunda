package testmod;

import static testmod.Probe.require;

import descent.RenderSnapshots;
import io.netty.buffer.Unpooled;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;

final class RuntimeBenchmark {
  private static volatile Object sink;

  static void run(ServerLevel level) {
    try {
      if (Boolean.getBoolean("descentprobe.render")) render(level);
      if (Boolean.getBoolean("descentprobe.render")) EnvironmentProbe.check(level);
      LightProbe.run(level);
      VerticalProbe.run(level);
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

  private static void render(ServerLevel level) throws ReflectiveOperationException {
    var type = Class.forName("testmod.probe.client.renderer.chunk.RenderChunk");
    var ctor = type.getDeclaredConstructor(LevelChunk.class);
    ctor.setAccessible(true);
    var lookup = type.getDeclaredMethod("getBlockState", BlockPos.class);
    lookup.setAccessible(true);
    var sections = type.getDeclaredField("sections");
    sections.setAccessible(true);
    var chunks = new LevelChunk[9];
    for (int i = 0; i < 9; i++) chunks[i] = level.getChunk(i % 3 - 1, i / 3 - 1);
    var p = new BlockPos(6, -1100, 6);
    var q = p.above(16);
    var chunk = chunks[4];
    level.setBlock(p, Blocks.STONE.defaultBlockState(), 2);
    level.setBlock(q, Blocks.STONE.defaultBlockState(), 2);
    var old = ctor.newInstance(chunk);
    level.setBlock(p, Blocks.GOLD_BLOCK.defaultBlockState(), 2);
    var changed = ctor.newInstance(chunk);
    require(
        lookup.invoke(old, p) == Blocks.STONE.defaultBlockState()
            && lookup.invoke(changed, p) == Blocks.GOLD_BLOCK.defaultBlockState(),
        "stale or mutable render snapshot");
    int index = chunk.getSectionIndex(q.getY());
    boolean reused =
        ((List<?>) sections.get(old)).get(index) == ((List<?>) sections.get(changed)).get(index);
    require(reused == RenderSnapshots.enabled(), "renderer injection missing");
    var state = chunk.getSection(index).getStates();
    var pos = q.getY() & 15;
    var tracker = (descent.OceanMask.Tracker) state;
    int rev = tracker.descent$waterRevision();
    var copy = RenderSnapshots.copy(state);
    require(rev == tracker.descent$waterRevision(), "read invalidated ocean mask");
    state.set(6, pos, 6, Blocks.IRON_BLOCK.defaultBlockState());
    require(rev != tracker.descent$waterRevision(), "stale mask after set");
    rev = tracker.descent$waterRevision();
    require(
        copy.get(6, pos, 6).is(Blocks.STONE)
            && RenderSnapshots.copy(state).get(6, pos, 6).is(Blocks.IRON_BLOCK),
        "direct set");
    state.getAndSetUnchecked(6, pos, 6, Blocks.GOLD_BLOCK.defaultBlockState());
    require(RenderSnapshots.copy(state).get(6, pos, 6).is(Blocks.GOLD_BLOCK), "unchecked set");
    require(rev != tracker.descent$waterRevision(), "stale mask after unchecked set");
    rev = tracker.descent$waterRevision();
    var buf = new FriendlyByteBuf(Unpooled.buffer());
    try {
      copy.write(buf);
      state.read(buf);
      require(rev != tracker.descent$waterRevision(), "stale mask after packet");
      require(RenderSnapshots.copy(state).get(6, pos, 6).is(Blocks.STONE), "packet read");
    } finally {
      buf.release();
    }
    var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    long thread = Thread.currentThread().threadId();
    long bytes = 0;
    long[] times = new long[160];
    for (int i = -40; i < times.length; i++) {
      level.setBlock(p, (i % 2 == 0 ? Blocks.STONE : Blocks.GOLD_BLOCK).defaultBlockState(), 2);
      long mem = bean.getThreadAllocatedBytes(thread);
      long start = System.nanoTime();
      for (var c : chunks) sink = ctor.newInstance(c);
      long end = System.nanoTime();
      if (i >= 0) {
        times[i] = end - start;
        bytes += bean.getThreadAllocatedBytes(thread) - mem;
      }
    }
    report("9 render snapshots", times);
    System.out.println(
        "PROBE render bytes per 9 chunks " + bytes / times.length + " reuse " + reused);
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
      if (!Boolean.getBoolean("descentprobe.render")) {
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
