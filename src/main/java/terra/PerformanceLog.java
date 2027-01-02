package terra;

import com.mojang.logging.LogUtils;
import java.util.Locale;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in local measurements. No collection, file writes or listeners when disabled. */
final class PerformanceLog {
  private static final long PERIOD = 10_000_000_000L;
  private final boolean frames;
  private long start, last, worst, total;
  private int count, over50, over100;

  PerformanceLog(boolean frames) {
    this.frames = frames;
  }

  static void register() {
    var ticks = new PerformanceLog(false);
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> ticks.last = System.nanoTime());
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> ticks.sample(System.nanoTime()));
    NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> ticks.reset(0));
    if (FMLEnvironment.dist == Dist.CLIENT) Client.register();
  }

  private void reset(long now) {
    start = last = now;
    count = over50 = over100 = 0;
    worst = total = 0;
  }

  void sample(long now) {
    if (start == 0 || last == 0) {
      reset(now);
      return;
    }
    long elapsed = now - last;
    last = now;
    worst = Math.max(elapsed, worst);
    total += elapsed;
    count++;
    if (elapsed >= 50_000_000L) over50++;
    if (elapsed >= 100_000_000L) over100++;
    if (now - start < PERIOD) return;
    if (total > 0)
      LogUtils.getLogger()
          .info(
              String.format(
                  Locale.ROOT,
                  frames
                      ? "Terra Profunda client %.1f FPS, mean %.2f ms/frame, worst %.2f ms/frame,"
                            + " >=50 ms %d, >=100 ms %d"
                      : "Terra Profunda server %.1f ticks/s, mean %.2f ms/tick, worst %.2f ms/tick,"
                            + " >=50 ms %d, >=100 ms %d",
                  count * 1e9 / (now - start),
                  total / 1e6 / count,
                  worst / 1e6,
                  over50,
                  over100));
    if (!frames && count > 0) ServerWork.report();
    reset(now);
  }

  private static final class Client {
    static void register() {
      var frames = new PerformanceLog(true);
      NeoForge.EVENT_BUS.addListener(
          (net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) ->
              frames.sample(System.nanoTime()));
    }
  }
}
