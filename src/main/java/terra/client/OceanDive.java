package terra.client;

import terra.internal.terracore.LoadedChunks;
import terra.Depth;
import terra.api.v1.DiveEvent;
import terra.VerticalRender;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client-only. One loaded column per active dive tick, no chunk requests or world edits. */
final class OceanDive {
  private static final SoundEvent CALL = SoundEvent.createVariableRangeEvent(
      ResourceLocation.fromNamespaceAndPath("terra", "ambient.ocean.deep_call"));
  private static final Random RANDOM = new Random();
  private static final DiveState state = new DiveState(RANDOM);
  private static SimpleSoundInstance current;
  private static ClientLevel world;

  private OceanDive() {}

  static void register() {
    NeoForge.EVENT_BUS.addListener(OceanDive::tick);
    NeoForge.EVENT_BUS.addListener(OceanDive::logout);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, OceanDive::color);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, OceanDive::fog);
  }

  private static void stop(Minecraft mc) {
    if (current == null) return;
    mc.getSoundManager().stop(current);
    current = null;
  }

  private static void reset(Minecraft mc) {
    stop(mc);
    world = null;
    state.reset();
    DiveLight.setStrength(0);
  }

  private static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
    reset(Minecraft.getInstance());
  }

  private static boolean submerged(Camera camera) {
    return world != null && camera.isInitialized() && camera.getEntity() != null
        && camera.getEntity().level() == world && camera.getFluidInCamera() == FogType.WATER;
  }

  private static void tick(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (world != mc.level) {
      if (world != null) reset(mc);
      if (!VerticalRender.applies(mc.level) || !Depth.hadal(mc.level)) return;
      world = mc.level;
    }
    if (world == null || mc.isPaused()) return;
    var camera = mc.gameRenderer.getMainCamera();
    int sea = world.getSeaLevel();
    boolean wet = mc.player != null && mc.player.isAlive()
        && camera.getPosition().y < sea - 24 && submerged(camera);
    double depth = wet ? sea - camera.getPosition().y : 0;
    boolean fade = false, calls = false, aided = false;
    if (depth > 24) {
      var options = VerticalRender.dive();
      fade = options.fade();
      calls = options.calls();
      var p = camera.getBlockPosition();
      if (fade || calls) {
        var chunk = LoadedChunks.at(world, p);
        if (chunk == null) depth = 0;
        else {
          var dive = new DiveEvent(chunk, p, sea, DiveColumn.open(chunk, p, sea));
          NeoForge.EVENT_BUS.post(dive);
          if (!dive.connected()) depth = 0;
          if (dive.fadeSuppressed()) fade = false;
        }
      } else depth = 0;
      if (camera.getEntity() instanceof LivingEntity viewer) {
        aided = viewer.hasEffect(MobEffects.NIGHT_VISION) || viewer.hasEffect(MobEffects.CONDUIT_POWER);
        if (viewer.hasEffect(MobEffects.BLINDNESS) || viewer.hasEffect(MobEffects.DARKNESS))
          fade = false;
      }
    }
    DiveLight.setStrength(state.fade(depth, aided, wet && fade));
    if (!calls) depth = 0;
    if (depth < DiveState.CALL_DEPTH - 12) stop(mc);
    if (state.call(depth)) {
      float pitch = .86f + RANDOM.nextFloat() * .16f;
      float volume = .48f + .18f * DiveLight.smooth((float) ((depth - DiveState.CALL_DEPTH) / 320));
      current = SimpleSoundInstance.forLocalAmbience(CALL, pitch, volume);
      mc.getSoundManager().play(current);
    }
  }

  private static void color(ViewportEvent.ComputeFogColor event) {
    float dark = state.darkness();
    if (dark <= 0 || !submerged(event.getCamera())) return;
    event.setRed(event.getRed() * (1 - .995f * dark));
    event.setGreen(event.getGreen() * (1 - .988f * dark));
    event.setBlue(event.getBlue() * (1 - .968f * dark));
  }

  private static void fog(ViewportEvent.RenderFog event) {
    float dark = state.darkness();
    if (dark <= 0 || event.isCanceled() || event.getType() != FogType.WATER
        || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || !submerged(event.getCamera())) return;
    float far = event.getFarPlaneDistance();
    float reduced = DiveLight.range(far, dark);
    if (reduced >= far || reduced <= event.getNearPlaneDistance()) return;
    event.setFarPlaneDistance(reduced);
    event.setCanceled(true);
  }
}
