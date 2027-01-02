package terra;

import com.mojang.logging.LogUtils;
import java.util.concurrent.atomic.LongAdder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** New DH task admission only. No waiting, cancelling jobs or mutating DH settings. */
public final class ServerWork {
  private static final boolean ADAPT = Boolean.parseBoolean(System.getProperty("terra.serverAdaptive", "true"));
  public static final boolean LOG = Boolean.getBoolean("terra.performanceLog");
  private static final ServerBudget budget = new ServerBudget();
  private static volatile ServerLevel owner;
  private static long start, prior;
  private static final LongAdder[] counts = new LongAdder[10];
  static { for (int i=0; i<counts.length; i++) counts[i]=new LongAdder(); }

  public static void mark(int i) { if (LOG) counts[i].increment(); }
  public static void stage(int i, long elapsed) {
    if (LOG) {
      counts[i].increment();
      counts[i+1].add(elapsed);
    }
  }

  static void report() {
    long[] sample = new long[counts.length];
    for (int i=0;i<counts.length;i++) sample[i]=counts[i].sumThenReset();
    LogUtils.getLogger().info("Terra worker totals: deep {} chunks {} ms, sea {} chunks {} ms, "
        + "mountain {} chunks {} ms, profile hits {}, shore hits {}, density hits {}, DH deferrals {}",
        sample[0],sample[1]/1_000_000,sample[2],sample[3]/1_000_000,sample[4],sample[5]/1_000_000,
        sample[6],sample[7],sample[8],sample[9]);
  }

  public static int limit(Object world) {
    return world != null && world == owner ? budget.limit() : Integer.MAX_VALUE;
  }

  static void register() {
    if (!ADAPT) return;
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> {
      var server = e.getServer();
      if (!server.isDedicatedServer()) return;
      var level = server.overworld();
      if (level == null || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof Strata)) return;
      if (owner != level) {
        budget.reset();
        owner = level;
        prior = 0;
      }
      start = System.nanoTime();
    });
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
      if (owner == null || e.getServer() != owner.getServer()) return;
      long now = System.nanoTime();
      // Include stalls between ticks (including commands). Ignore normal pacing.
      budget.sample(Math.max(now - start, prior == 0 ? 0 : now - prior - 50_000_000L));
      prior = now;
    });
    NeoForge.EVENT_BUS.addListener((EntityTeleportEvent e) -> {
      if (owner != null && e.getEntity() instanceof ServerPlayer p && p.level() == owner
          && owner.getServer().isSameThread()
          && p.distanceToSqr(e.getTargetX(),e.getTargetY(),e.getTargetZ()) >= 32 * 32)
        budget.pressure();
    });
    NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> {
      owner = null;
      budget.reset();
      prior = start = 0;
    });
  }
}
