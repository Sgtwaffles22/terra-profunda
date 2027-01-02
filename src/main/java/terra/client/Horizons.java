package terra.client;

import terra.internal.terracore.LoadedChunks;
import com.mojang.logging.LogUtils;
import terra.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.material.FogType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;

/** Client thread only. Camera checks never request terrain or touch server chunks. */
public final class Horizons {
  public interface Bridge {
    void update(HorizonOptions profile, boolean local, boolean busy);

    void release();

    String detail();

    int distance();
  }

  private static Bridge bridge;
  private static boolean installed, failed;
  private static HorizonOptions settings = HorizonOptions.DEFAULT;
  private static int ticks, fps;
  private static final terra.LocalLoad load = new terra.LocalLoad();
  private static final DistantWork.TravelPressure travelPressure = new DistantWork.TravelPressure();
  // Check both live and recently completed integrated ticks as well as the smoothed average.
  // Never read chunk state or wait on the server from the client thread.
  private static final DistantWork.TickPressure lag = new DistantWork.TickPressure();
  private static double lastX, lastY, lastZ, mspt;
  private static boolean pressure, spike, closed, active, first = true;
  private static long worldTick;
  private static ClientLevel world;
  private static int maskDepth;
  private static double sampledX, sampledY, sampledZ;
  private static String reason = "open";
  private static final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

  private Horizons() {}

  static void register() {
    installed =
        ModList.get()
            .getModContainerById("distanthorizons")
            .map(m -> m.getModInfo().getVersion().toString().equals("3.5.0"))
            .orElse(false);
    if (!installed) return;
    NeoForge.EVENT_BUS.addListener(Horizons::tick);
    NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.tick.ServerTickEvent.Pre e) -> lag.begin(System.nanoTime()));
    NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.tick.ServerTickEvent.Post e) -> lag.end(System.nanoTime()));
    NeoForge.EVENT_BUS.addListener(Horizons::hud);
    NeoForge.EVENT_BUS.addListener(Horizons::logout);
  }

  static String status() {
    return !installed
        ? "DH 3.5 integration unavailable"
        : failed
            ? "Unsupported DH build · using DH defaults"
            : bridge == null ? "DH 3.5 · Surface optimization active" : bridge.detail();
  }

  private static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
    OceanView.clear();
    NetherView.reset();
    reset();
  }

  private static void reset() {
    statistics = "";
    HorizonProgress.reset();
    DistantWork.travel(null, 0, 0);
    active = false;
    closed = false;
    world = null;
    lag.reset();
    pressure = spike = false;
    first = true;
    ticks = 0;
    travelPressure.reset();
    load.reset();
    reason = "open";
    if (bridge != null)
      try {
        bridge.release();
      } catch (LinkageError | RuntimeException e) {
        failed = true;
        LogUtils.getLogger().warn("Cannot release DH overrides", e);
      }
  }

  static boolean spike() {
    return lag.spike(System.nanoTime());
  }

  static boolean easeDetail() {
    return lag.easeDetail(System.nanoTime());
  }

  static boolean busy(int target, int fps, double mspt, double movement) {
    return (fps > 0 && fps < target * .87) || mspt > 43 || movement > 9;
  }

  private static void tick(ClientTickEvent.Post e) {
    var mc = Minecraft.getInstance();
    if (world != mc.level && world != null) reset();
    if (!VerticalRender.applies(mc.level) || mc.player == null) {
      OceanView.clear();
      if (active) reset();
      return;
    }
    settings = HorizonOptions.current();
    // The water limit is independent of graphics overrides and local generation budgets.
    var cam = mc.gameRenderer.getMainCamera();
    if (cam.isInitialized())
      OceanView.update(
          mc.level,
          settings.oceanFloorLimit(),
          cam.getFluidInCamera() == FogType.NONE,
          cam.getPosition().y);
    else OceanView.clear();
    if (failed) return;
    maskDepth = VerticalRender.visibility().depth();

    var server = mc.getSingleplayerServer();
    boolean local = server != null && settings.work() != 0;
    try {
      // Register both optional draw callbacks even when no DH performance
      // override is requested. Constructing the adapter does not change settings.
      if (bridge == null)
        bridge = (Bridge) Class.forName("terra.client.DhAdapter").getConstructor().newInstance();
      if (!settings.enabled() && !local) {
        if (active) reset();
        return;
      }
      if (!cam.isInitialized()) return;
      active = true;
      world = mc.level;
      var p = cam.getPosition();
      fps = mc.getFps();
      mspt = server == null ? 0 : server.getCurrentSmoothedTickTime();
      double dx = p.x - lastX, dy = p.y - lastY, dz = p.z - lastZ;
      boolean stress =
          settings.throttle()
              && !first
              && (busy(settings.target(), fps, mspt, dx * dx + dy * dy + dz * dz)
                  || (local && lag.busy(System.nanoTime())));
      boolean fresh = first;
      if (local && !first && !mc.isPaused()) DistantWork.travel(server.overworld(), dx, dz);
      else DistantWork.travel(null, 0, 0);
      lastX = p.x;
      lastY = p.y;
      lastZ = p.z;
      first = false;
      boolean wasLimited = load.limited();
      if (!local || !settings.throttle()) load.reset();
      else if (!mc.isPaused()) {
        double movement = fresh ? 0 : dx * dx + dz * dz;
        load.tick(movement);
        if (ticks % 10 == 0 || (movement >= 256 && !wasLimited)) {
          int missing = 0;
          boolean center = true;
          if (load.checkChunks()) {
            int cx = cam.getBlockPosition().getX() >> 4, cz = cam.getBlockPosition().getZ() >> 4;
            var chunks = mc.level.getChunkSource();
            for (int i = -1; i <= 1; i++)
              for (int k = -1; k <= 1; k++) {
                if (chunks.getChunkNow(cx + i, cz + k) != null) continue;
                missing++;
                if (i == 0 && k == 0) center = false;
              }
          }
          var rt = Runtime.getRuntime();
          load.sample(rt.totalMemory() - rt.freeMemory(), rt.maxMemory(), center, missing);
        }
      }
      boolean wasArriving = HorizonProgress.arriving();
      boolean previous = pressure;
      pressure =
          travelPressure.tick(
              local && settings.throttle(),
              mc.isPaused(),
              stress || load.limited(),
              fresh ? 0 : dx * dx + dy * dy + dz * dz);
      if (local) {
        HorizonProgress.tick(
            server.overworld(),
            p.x,
            p.z,
            cam.getYRot(),
            fresh ? 0 : dx,
            fresh ? 0 : dz,
            mc.options.getEffectiveRenderDistance(),
            bridge.distance(),
            pressure,
            mc.isPaused(),
            load.limited());
        HorizonProgress.client(mc.level);
      } else HorizonProgress.reset();
      ticks++;
      if (settings.enabled()
          && (ticks % 4 == 1 || p.distanceToSqr(sampledX, sampledY, sampledZ) > 4)) {
        sampledX = p.x;
        sampledY = p.y;
        sampledZ = p.z;
        closed = settings.caves() && enclosed(world, cam.getBlockPosition());
        worldTick = world.getGameTime();
      }
      // Cut the runtime lease on the leading edge, even between regular
      // updates. Release it only on the normal recovery cadence.
      boolean urgent = local && settings.throttle() && !mc.isPaused() && spike();
      boolean rising = urgent && !spike;
      spike = urgent;
      if (wasLimited != load.limited()
          || rising
          || ticks % 20 == 1
          || previous != pressure
          || wasArriving != HorizonProgress.arriving()) bridge.update(settings, local, pressure);
    } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
      failed = true;
      reset();
      LogUtils.getLogger().warn("Optional DH integration unavailable", error);
    }
  }

  // Check sky exposure and sight lines through the loaded terrain. A missing chunk
  // or a single open path keeps the horizon visible. Never infer closure from Y alone.
  private static boolean enclosed(ClientLevel level, BlockPos p) {
    if (p.getY() > 56 || level.getBrightness(LightLayer.SKY, p) > 0 || level.canSeeSky(p))
      return false;
    int px = p.getX(), py = p.getY(), pz = p.getZ();
    for (int i = 0; i < 50; i++) {
      double a = i * Math.PI / 8;
      double dy = i == 48 ? 1 : i == 49 ? -1 : (i / 16 - 1) * .65;
      double dx = Math.cos(a), dz = Math.sin(a);
      boolean hit = false;
      for (int d = 2; d <= 72; d += 2) {
        int x = px + (int) Math.round(dx * d * (i >= 48 ? 0 : 1)),
            z = pz + (int) Math.round(dz * d * (i >= 48 ? 0 : 1));
        int y = py + (int) Math.round(dy * d);
        if (y < level.getMinBuildHeight()) {
          hit = true;
          break;
        }
        var chunk = LoadedChunks.at(level, x, z);
        if (chunk == null) return false;
        var state = chunk.getBlockState(pos.set(x, y, z));
        if (state.isSolidRender(level, pos)) {
          hit = true;
          break;
        }
        if ((d & 7) == 0 && level.getBrightness(LightLayer.SKY, pos) > 0) return false;
      }
      if (!hit) return false;
    }
    return true;
  }

  static String policy(
      HorizonOptions opt,
      boolean enclosed,
      boolean diving,
      boolean waterBelow,
      double y,
      float pitch,
      int depth) {
    if (!opt.enabled()) return "open";
    if (opt.ocean() && diving && y < 62 - depth) return "submerged";
    if (opt.ocean() && !diving && waterBelow && pitch > 82 && y < 78 && y >= 62) return "ocean";
    if (opt.caves() && enclosed) return "cave";
    return "open";
  }

  public static boolean skip() {
    // The camera has already selected a black clear color and a fog end
    // inside the near mesh. A surface LOD drawn behind it would show through.
    if (NetherView.cavern()) {
      reason = "cave";
      return true;
    }
    float squall = AlpineWeather.stormFog();
    if (squall > 0
        && AlpineWeather.squallDistance(squall)
            < .65f * Minecraft.getInstance().gameRenderer.getRenderDistance()) {
      reason = "whiteout";
      return true;
    }
    if (!active || failed || !settings.enabled()) return false;
    var mc = Minecraft.getInstance();
    if (mc.level != world || mc.player == null || world == null || mc.player.isSpectator()) {
      reason = "open";
      return false;
    }
    var cam = mc.gameRenderer.getMainCamera();
    var p = cam.getBlockPosition();
    boolean inside =
        closed
            && world.getGameTime() - worldTick <= 4
            && cam.getPosition().distanceToSqr(sampledX, sampledY, sampledZ) < 4;
    boolean covered =
        OceanRenderer.instance != null
            && OceanRenderer.instance.hidden(p.getX() >> 4, p.getZ() >> 4);
    reason =
        policy(
            settings,
            inside,
            cam.getFluidInCamera() == FogType.WATER,
            covered,
            cam.getPosition().y,
            cam.getXRot(),
            maskDepth);
    return !reason.equals("open");
  }

  private static String statistics = "";
  private static long nextStats;

  private static void hud(RenderGuiEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (active && settings.overlay() && !mc.options.hideGui) {
      var g = event.getGuiGraphics();
      g.drawString(
          mc.font,
          "DH "
              + reason
              + " · "
              + fps
              + " FPS · "
              + (mspt > 0 ? Math.round(mspt) + " ms/t · " : "")
              + (load.lowMemory()
                  ? "heap pressure"
                  : load.limited() ? "loading nearby chunks" : pressure ? "limited" : "normal"),
          6,
          g.guiHeight() - 55,
          0xffc6f9ed);
      if (HorizonProgress.view() != null) {
        long now = System.nanoTime();
        if (statistics.isEmpty() || now - nextStats >= 0) {
          statistics = HorizonProgress.stats();
          nextStats = now + 500_000_000L;
        }
        g.drawString(mc.font, statistics, 6, g.guiHeight() - 66, 0xffa9d8ff);
      }
      g.drawString(mc.font, status(), 6, g.guiHeight() - 44, 0xfff1da99);
    }
  }
}
