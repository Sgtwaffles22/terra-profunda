package terra;

import com.mojang.datafixers.util.Pair;
import com.mojang.logging.LogUtils;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.commands.CommandResultCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceOrTagArgument;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Player jobs and the synchronous scripted summit shortcut. All registry, world and message access stays on the server thread. */
public final class BiomeSearch {
  private static final int LIMIT = 8;
  private static final ArrayDeque<BiomeSearch> jobs = new ArrayDeque<>();
  private static ThreadPoolExecutor worker;
  private final CommandSourceStack source;
  private final ResourceOrTagArgument.Result<Biome> target;
  private final Set<Holder<Biome>> matches;
  private final Strata strata;
  private final Scan scan;
  private final long start = System.nanoTime();
  private Future<BlockPos> summit;
  private Holder<Biome> found;

  static void register() {
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
    NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> clear());
    NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.OnDatapackSyncEvent e) -> {
      if (e.getPlayer() == null) clear();
    });
  }

  private static void clear() {
    for (var job : jobs) if (job.summit != null) job.summit.cancel(true);
    jobs.clear();
    if (worker != null) worker.shutdownNow();
    worker = null;
  }

  private BiomeSearch(CommandSourceStack source, ResourceOrTagArgument.Result<Biome> target,
                      Strata strata, Set<Holder<Biome>> matches) {
    this.source = source;
    this.target = target;
    this.strata = strata;
    this.matches = matches;
    var level = source.getLevel();
    var origin = BlockPos.containing(source.getPosition());
    scan = new Scan(origin, Mth.outFromOrigin(origin.getY(), level.getMinBuildHeight()+1,
        level.getMaxBuildHeight(), 64).toArray(), level.getChunkSource().randomState().sampler());
  }

  // Scripts must receive the real distance immediately. Return null for vanilla handling.
  public static Integer request(CommandSourceStack source, ResourceOrTagArgument.Result<Biome> target)
      throws com.mojang.brigadier.exceptions.CommandSyntaxException {
    if (!source.getServer().isSameThread()
        || !(source.getLevel().getChunkSource().getGenerator().getBiomeSource() instanceof Strata strata))
      return null;
    var player = source.getPlayer();
    boolean direct = player != null && source.withSource(player) == source
        && source.callback() == CommandResultCallback.EMPTY;
    if (direct && (jobs.size() >= LIMIT || jobs.stream().anyMatch(j -> j.source.getPlayer() == player))) {
      source.sendFailure(Component.literal("Biome search busy. Please wait for the current search."));
      return 0;
    }
    var matches = new HashSet<Holder<Biome>>();
    for (var h : strata.possibleBiomes()) if (target.test(h)) matches.add(h);
    if (matches.isEmpty()) return null;
    boolean peakOnly = matches.size() == 1 && strata.uniqueSummit(matches.iterator().next());
    if (!direct && !peakOnly) return null;
    var job = new BiomeSearch(source, target, strata, matches);
    if (peakOnly) {
      job.found = matches.iterator().next();
      if (!direct) {
        var pos = job.scan.peaks(strata.mountains);
        if (pos == null)
          throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(
              Component.translatable("commands.locate.biome.not_found", target.asPrintable())).create();
        return job.show(pos);
      }
      if (worker == null) {
        worker = new ThreadPoolExecutor(1, 1, 20, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(LIMIT), r -> {
              var thread = new Thread(r, "Terra summit survey");
              thread.setDaemon(true);
              thread.setPriority(Thread.NORM_PRIORITY - 1);
              return thread;
            });
        worker.allowCoreThreadTimeOut(true);
      }
      var scan = job.scan;
      var mountains = strata.mountains;
      worker.purge();
      job.summit = worker.submit(() -> scan.peaks(mountains));
    }
    jobs.addLast(job);
    source.sendSuccess(() -> Component.literal("Searching for " + target.asPrintable() + "…"), false);
    return 1;
  }

  // Pure seeded survey. It has no references to players, levels or chunk storage.
  private record Scan(BlockPos origin, int[] heights, Climate.Sampler climate,
                      Iterator<BlockPos.MutableBlockPos> spiral) {
    Scan(BlockPos origin, int[] heights, Climate.Sampler climate) {
      this(origin, heights, climate, BlockPos.spiralAround(BlockPos.ZERO, 6400 / 32,
          Direction.EAST, Direction.SOUTH).iterator());
    }

    BlockPos peaks(Ascension mountains) {
      // Preserve vanilla spiral and height order, including non-aligned origins.
      int[] ys = Arrays.stream(heights).filter(y -> (y & ~3) >= 232
          && (y & ~3) <= mountains.peak + 48).toArray();
      if (ys.length == 0) return null;
      while (spiral.hasNext()) {
        if (Thread.currentThread().isInterrupted()) return null;
        var step = spiral.next();
        int x = origin.getX() + step.getX()*32, z = origin.getZ() + step.getZ()*32;
        var p = mountains.profile(climate, x & ~3, z & ~3);
        if (p.bed() < 256) continue;
        for (int y : ys)
          if (Ascension.summitAt(p, y & ~3)) return new BlockPos(x,y,z);
      }
      return null;
    }
  }

  // Other biomes can involve third-party registry rules. Budget them on the main thread.
  private BlockPos column() {
    var step = scan.spiral.next();
    int x = scan.origin.getX() + step.getX()*32, z = scan.origin.getZ() + step.getZ()*32;
    for (int y : scan.heights) {
      var biome = strata.getNoiseBiome(x >> 2, y >> 2, z >> 2, scan.climate);
      if (matches.contains(biome)) {
        found = biome;
        return new BlockPos(x,y,z);
      }
    }
    return null;
  }

  private static void tick(MinecraftServer server) {
    if (jobs.isEmpty()) return;
    long deadline = System.nanoTime() + 2_000_000L;
    for (int n = jobs.size(); n > 0 && System.nanoTime() - deadline < 0; n--) {
      var job = jobs.removeFirst();
      try {
        if (!job.advance(server, deadline)) jobs.addLast(job);
      } catch (Exception ex) {
        LogUtils.getLogger().warn("Terra biome search failed", ex);
        job.source.sendFailure(Component.literal("Biome search failed."));
      }
    }
  }

  private boolean advance(MinecraftServer server, long deadline) throws Exception {
    var player = source.getPlayer();
    if (player == null || player.hasDisconnected() || player.isRemoved()
        || server.getLevel(source.getLevel().dimension()) != source.getLevel()) {
      if (summit != null) summit.cancel(true);
      return true;
    }
    BlockPos pos = null;
    if (summit != null) {
      if (!summit.isDone()) return false;
      pos = summit.get();
    } else {
      while (scan.spiral.hasNext()) {
        if (System.nanoTime() - deadline >= 0) return false;
        pos = column();
        if (pos != null) break;
      }
    }
    if (pos == null)
      source.sendFailure(Component.translatable("commands.locate.biome.not_found", target.asPrintable()));
    else show(pos);
    return true;
  }

  private int show(BlockPos pos) {
    return net.minecraft.server.commands.LocateCommand.showLocateResult(source, target, scan.origin,
        Pair.of(pos, found), "commands.locate.biome.success", true,
        Duration.ofNanos(System.nanoTime() - start));
  }
}
