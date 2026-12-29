package descent.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.api.interfaces.config.*;
import com.seibel.distanthorizons.api.methods.events.DhApiEventRegister;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.*;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.*;
import descent.HorizonOptions;
import java.util.*;

/** The only class with a hard DH API reference. Loaded on a client with the optional mod. */
public final class DhAdapter implements Horizons.Bridge {
  private static final String USER = "The Long Descent";
  private String detail = "Waiting for DH";
  private final List<Lease<?>> leases = new ArrayList<>();
  private Lease<Integer> blend, workers;
  private Lease<Boolean> textures, quick, healthy;
  private Lease<Double> time, radius;
  private Lease<EDhApiGeneratorPlan> plan;
  private Lease<EDhApiHorizontalQuality> quality;
  private IDhApiConfig config;

  public DhAdapter() {
    var normal =
        DhApiEventRegister.on(
            DhApiBeforeRenderEvent.class,
            new DhApiBeforeRenderEvent() {
              public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> e) {
                if (Horizons.skip()) e.cancelEvent();
              }
            });
    var deferred =
        DhApiEventRegister.on(
            DhApiBeforeDeferredRenderEvent.class,
            new DhApiBeforeDeferredRenderEvent() {
              public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> e) {
                if (Horizons.skip()) e.cancelEvent();
              }
            });
    if (!normal.success || !deferred.success)
      throw new IllegalStateException("DH rejected render listeners");
  }

  // Own only previously idle entries. Do not clear an override taken over by another mod.
  static final class Lease<T> {
    final IDhApiConfigValue<T> key;
    T mine;

    Lease(IDhApiConfigValue<T> key) {
      this.key = key;
    }

    boolean apply(T next) {
      if (key == null || !key.getCanBeOverrodeByApi()) return false;
      T active = key.getApiValue();
      if (active != null && !Objects.equals(active, mine)) {
        mine = null;
        return false;
      }
      if (Objects.equals(next, key.getTrueValue())) next = null;
      if (!Objects.equals(next, active)) {
        if (next == null) {
          if (!key.clearValue()) return false;
        } else if (!key.setValue(next, USER)) return false;
      }
      mine = next;
      return true;
    }

    void clear() {
      if (mine != null) apply(null);
    }
  }

  private <T> Lease<T> track(IDhApiConfigValue<T> key) {
    var l = new Lease<>(key);
    leases.add(l);
    return l;
  }

  // DH 3.5 exposes the second-pass cap as a ConfigEntry but not on IDhApiWorldGenerationConfig.
  // Wrap it with the same temporary API adapter DH uses itself. Other layouts opt out.
  @SuppressWarnings("unchecked")
  private <T> Lease<T> optional(String name) {
    try {
      var entry =
          Class.forName("com.seibel.distanthorizons.core.config.Config$Common$WorldGenerator")
              .getField(name);
      var wrapper = Class.forName("com.seibel.distanthorizons.core.config.api.DhApiConfigValue");
      return track(
          (IDhApiConfigValue<T>)
              wrapper.getConstructor(entry.getType()).newInstance(entry.get(null)));
    } catch (ReflectiveOperationException | LinkageError | RuntimeException ex) {
      return track(null);
    }
  }

  private void bind(IDhApiConfig cfg) {
    release();
    leases.clear();
    var graphics = cfg.graphics();
    blend = track(graphics.getBiomeBlending());
    textures = track(graphics.texture().texturesEnabled());
    quality = track(graphics.horizontalQuality());
    workers = track(cfg.multiThreading().threadCount());
    time = track(cfg.multiThreading().threadRuntimeRatio());
    plan = track(cfg.worldGenerator().GeneratorPlan());
    radius = optional("surfaceRegenMaxDistancePercent");
    quick = optional("pauseIfMovingQuickly");
    healthy = optional("limitIfServerUnhealthy");
    config = cfg;
  }

  public void update(HorizonOptions t, boolean local, boolean busy) {
    var cfg = DhApi.Delayed.configs;
    if (cfg == null) return;
    if (cfg != config) bind(cfg);
    int p = t.enabled() ? t.profile() : -1;
    int nativeBlend = blend.key.getTrueValue();
    blend.apply(p < 0 || p >= 2 ? null : Integer.valueOf(Math.min(nativeBlend, p)));
    textures.apply(p >= 0 && t.textures() && p < 2 ? Boolean.FALSE : null);
    quality.apply(
        switch (p) {
          case 0 -> EDhApiHorizontalQuality.LOW;
          case 2 -> EDhApiHorizontalQuality.HIGH;
          case 3 -> EDhApiHorizontalQuality.EXTREME;
          default -> null;
        });
    local = local && t.work() != 0;
    var budget =
        local
            ? descent.DistantWork.budget(
                t.work(), Runtime.getRuntime().availableProcessors(), t.throttle() && busy)
            : null;
    workers.apply(local ? budget.threads() : null);
    time.apply(local ? budget.runtime() : null);
    quick.apply(local && t.throttle() ? Boolean.TRUE : null);
    healthy.apply(local && t.throttle() ? Boolean.TRUE : null);
    var initial = plan.key.getTrueValue();
    boolean surface =
        local && t.detail() == 0 && initial == EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS;
    plan.apply(surface ? EDhApiGeneratorPlan.SURFACE_ONLY : null);
    boolean two = local && plan.key.getValue() == EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS;
    double factor = t.detail() * .01;
    if (radius.key != null && radius.key.getTrueValue() >= 0)
      factor = Math.min(factor, radius.key.getTrueValue());
    boolean limited = radius.apply(two ? Double.valueOf(factor) : null);
    int distance = cfg.graphics().chunkRenderDistance().getValue();
    detail =
        "DH "
            + distance
            + " chunks · "
            + (!local
                ? "server managed"
                : two && limited
                    ? "detail " + Math.round(distance * factor) + " chunks"
                    : plan.key.getValue() == EDhApiGeneratorPlan.SURFACE_ONLY
                        ? "surface only"
                        : "DH generation settings");
    if (local)
      detail +=
          " · " + workers.key.getValue() + " × " + Math.round(100 * time.key.getValue()) + "%";
  }

  public String detail() {
    return detail;
  }

  public void release() {
    for (var lease : leases) lease.clear();
    detail = "DH settings restored";
  }
}
