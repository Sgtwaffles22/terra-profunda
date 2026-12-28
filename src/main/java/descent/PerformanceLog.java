package descent;

import com.mojang.logging.LogUtils;
import java.util.Locale;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Opt-in local measurements. No collection, file writes or listeners when disabled. */
final class PerformanceLog {
  private static final long PERIOD = 10_000_000_000L;
  private long start, last, worst, total;
  private int count, over50, over100;

  static void register() {
    var ticks = new PerformanceLog();
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> ticks.last = System.nanoTime());
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> ticks.sample(System.nanoTime()));
    NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> ticks.reset(0));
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
                  "Long Descent server %.1f ticks/s, mean %.2f ms/tick, worst %.2f ms/tick,"
                      + " >=50 ms %d, >=100 ms %d",
                  count * 1e9 / (now - start),
                  total / 1e6 / count,
                  worst / 1e6,
                  over50,
                  over100));
    reset(now);
  }
}
