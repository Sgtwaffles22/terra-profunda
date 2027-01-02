package terra.client;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.api.interfaces.config.*;
import com.seibel.distanthorizons.api.methods.events.DhApiEventRegister;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.*;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.*;
import com.seibel.distanthorizons.core.config.Config;
import com.seibel.distanthorizons.core.config.types.ConfigEntry;
import terra.DistantWork;
import terra.HorizonOptions;
import terra.HorizonProgress;
import terra.NetherView;
import java.util.*;

/** The only class with a hard DH API reference. Loaded on a client with the optional mod. */
public final class DhAdapter implements Horizons.Bridge {
  private static final String USER = "Terra Profunda";
  private String detail = "Waiting for DH";
  private double previousRuntime;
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
    // Guard the post-process separately. Do not apply optional LOD culling
    // rules here: ocean views still need their normal fog.
    var fog =
        DhApiEventRegister.on(
            DhApiBeforeFogRenderEvent.class,
            new DhApiBeforeFogRenderEvent() {
              public void beforeRender(
                  DhApiCancelableEventParam<DhApiBeforeFogRenderEvent.EventParam> e) {
                if (NetherView.cavern()) {
                  e.cancelEvent();
                  return;
                }
                if (e.value == null) return;
                var frame = e.value.getFogRenderParam();
                if (frame == null) return;
                float start = frame.getFarFogStartPercent();
                float adjusted = AlpineWeather.horizon(start, frame.getFarFogEndPercent());
                float squall = AlpineWeather.stormFog();
                if (squall > 0) {
                  // Match the nearby fade using this frame's fraction of DH's radius.
                  float fraction =
                      AlpineWeather.squallDistance(squall) / (16f * Math.max(1, distance()));
                  float end = Math.min(frame.getFarFogEndPercent(), fraction);
                  adjusted = Math.min(adjusted, end * .5f);
                  frame.setFarFogEndPercent(end);
                }
                if (adjusted != start) frame.setFarFogStartPercent(adjusted);
              }
            });
    if (!normal.success || !deferred.success || !fog.success)
      throw new IllegalStateException("DH rejected render listeners");
  }

  // Own only previously idle entries. Do not clear an override taken over by another mod.
  static final class Lease<T> {
    final IDhApiConfigValue<T> key;
    final ConfigEntry<?> owner;
    T mine;

    Lease(IDhApiConfigValue<T> key, ConfigEntry<?> owner) {
      this.key = key;
      this.owner = owner;
    }

    boolean apply(T next) {
      if (key == null || !key.getCanBeOverrodeByApi()) return false;
      T active = key.getApiValue();
      if (active != null
          && (!Objects.equals(active, mine)
              || (owner != null && !USER.equals(owner.getApiUser())))) {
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
    return track(key, null);
  }

  // DH's core entry also identifies a takeover at the same numeric value.
  private <T> Lease<T> track(IDhApiConfigValue<T> key, ConfigEntry<?> owner) {
    var l = new Lease<>(key, owner);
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
      var raw = (ConfigEntry<?>) entry.get(null);
      return track(
          (IDhApiConfigValue<T>) wrapper.getConstructor(entry.getType()).newInstance(raw), raw);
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
    workers =
        track(cfg.multiThreading().threadCount(), Config.Common.MultiThreading.numberOfThreads);
    time =
        track(
            cfg.multiThreading().threadRuntimeRatio(),
            Config.Common.MultiThreading.threadRunTimeRatio);
    plan = track(cfg.worldGenerator().GeneratorPlan(), Config.Common.WorldGenerator.generatorPlan);
    radius = optional("surfaceRegenMaxDistancePercent");
    quick = optional("pauseIfMovingQuickly");
    healthy = optional("limitIfServerUnhealthy");
    config = cfg;
  }

  public int distance() {
    var cfg = DhApi.Delayed.configs;
    return cfg == null ? 64 : cfg.graphics().chunkRenderDistance().getValue();
  }

  public void update(HorizonOptions t, boolean local, boolean busy) {
    var view = HorizonProgress.view();
    update(
        t,
        local,
        busy,
        view == null ? 1 : view.progress(),
        HorizonProgress.stationary(),
        view != null && view.previewFirst());
  }

  void update(
      HorizonOptions t,
      boolean local,
      boolean busy,
      double progress,
      boolean stationary,
      boolean previewFirst) {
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
            ? DistantWork.budget(
                t.work(), Runtime.getRuntime().availableProcessors(), t.throttle() && busy)
            : null;
    workers.apply(local ? budget.threads() : null);
    double runtime =
        !local
            ? 0
            : t.throttle()
                ? DistantWork.adaptiveTime(t.work(), budget, stationary, previousRuntime)
                : budget.runtime();
    if (local && t.throttle() && busy && HorizonProgress.arriving())
      runtime = Math.min(.20, runtime);
    // Smooth bursts by adjusting only the existing runtime lease. Never rebuild
    // pools, reorder requests, or reduce the eventual detail radius.
    if (local
        && t.throttle()
        && !previewFirst
        && t.detail() > 0
        && Horizons.easeDetail()
        && plan.key.getValue() == EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS)
      runtime = Math.min(.65, runtime);
    if (local && t.throttle() && Horizons.spike()) runtime = Math.min(.25, runtime);
    // Leave at least one retrieval available. No plan, worker count or radius changes.
    if (local && t.throttle() && HorizonProgress.constrained()) runtime = Math.min(.15, runtime);
    boolean managed = time.apply(local ? runtime : null);
    previousRuntime = managed && local && t.throttle() ? runtime : 0;
    quick.apply(local && t.throttle() ? Boolean.TRUE : null);
    healthy.apply(local && t.throttle() ? Boolean.TRUE : null);
    var initial = plan.key.getTrueValue();
    // A temporary native plan also covers first-time 4x4 tiles. Changing plans makes DH
    // reconsider its missing sections, so switch only at the start and end of this phase.
    boolean surface =
        local
            && (t.detail() == 0 || previewFirst)
            && initial == EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS;
    boolean ours = plan.apply(surface ? EDhApiGeneratorPlan.SURFACE_ONLY : null);
    boolean two = local && plan.key.getValue() == EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS;
    double factor = t.detail() * .01;
    if (radius.key != null && radius.key.getTrueValue() >= 0)
      factor = Math.min(factor, radius.key.getTrueValue());
    int distance = cfg.graphics().chunkRenderDistance().getValue();
    double staged = DistantWork.detailLimit(distance, factor, progress);
    boolean limited = radius.apply(two ? staged : null);
    detail =
        "DH "
            + distance
            + " chunks · "
            + (!local
                ? "server managed"
                : two && limited
                    ? "detail "
                        + Math.round(distance * staged)
                        + (staged < factor ? "/" + Math.round(distance * factor) : "")
                        + " chunks"
                    : plan.key.getValue() == EDhApiGeneratorPlan.SURFACE_ONLY
                        ? (ours && surface && t.detail() > 0 ? "surface previews" : "surface only")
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
    previousRuntime = 0;
    detail = "DH settings restored";
  }
}
