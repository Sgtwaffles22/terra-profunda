package terra.client;

import terra.internal.terracore.LoadedChunks;
import terra.Atmosphere;
import terra.Depth;
import terra.NetherView;
import terra.VerticalRender;
import java.util.Random;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Local exposure to the high ranges. Rendering never queries the terrain generator. */
public final class AlpineWeather {
  private static SoundEvent sound(String name) {
    return SoundEvent.createVariableRangeEvent(
        ResourceLocation.fromNamespaceAndPath("terra", "ambient.alpine." + name));
  }

  private static final SoundEvent[] LOOPS = {
    sound("breeze"), sound("ridge"), sound("summit"), sound("whiteout")
  };
  private static final SoundEvent[] GUSTS = {
    sound("wind"), sound("sweep"), sound("whistle"), sound("blast")
  };
  private static final Random gusts = new Random();
  private static ClientLevel world;
  private static final WindSound[] layers = new WindSound[LOOPS.length];
  private static WindSound current;
  private static boolean active;
  private static float position;
  private static int lastGust = -1;
  private static int retry;
  private static int next;
  private static float storm, clear;

  private AlpineWeather() {}

  static void register() {
    NeoForge.EVENT_BUS.addListener(AlpineWeather::tick);
    NeoForge.EVENT_BUS.addListener(PlanetAmbience::tick);
    NeoForge.EVENT_BUS.addListener(AlpineWeather::logout);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AlpineWeather::fog);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, AlpineWeather::color);
  }

  private static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
    stop(Minecraft.getInstance());
    world = null;
  }

  private static void stop(Minecraft mc) {
    stopWind(mc);
    stopIndoor(mc);
    stopCall(mc);
    white = clear = storm = valley = basin = 0;
    exposure = open = 1;
    surveyDelay = calls = highWalls = waterfallScan = waterfallDelay = 0;
    squallTicks = squallDelay = 0;
    java.util.Arrays.fill(validUntil, 0);
  }

  private static void stopWind(Minecraft mc) {
    if (current != null) mc.getSoundManager().stop(current);
    for (int i = 0; i < layers.length; i++) {
      if (layers[i] != null) mc.getSoundManager().stop(layers[i]);
      layers[i] = null;
    }
    active = false;
    current = null;
    next = retry = 0;
  }

  // Reach a light breeze over the first 16 blocks, then build toward summit strength.
  static float strength(double y, VerticalRender.Wind wind) {
    float climb = (float) (y - wind.startY());
    float summit = DiveLight.smooth(climb / Math.max(80, 500 - wind.startY()));
    return wind.volume() * .01f * DiveLight.smooth(climb / 16) * (.36f + .64f * summit);
  }

  private static final class WindSound extends AbstractTickableSoundInstance {
    private float gain;

    WindSound(SoundEvent event, boolean loop, float pitch, float gain) {
      super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
      this.pitch = pitch;
      this.gain = gain;
      this.volume = gain * .08f;
      relative = true;
      attenuation = SoundInstance.Attenuation.NONE;
      looping = loop;
    }

    @Override
    public void tick() {
      volume += (gain - volume) * .085f;
    }
  }

  // Advance one sound at a time. Only a neighbouring pair needs to play during a transition.
  static float band(double y, VerticalRender.Wind options, float snow) {
    float climb =
        Math.clamp((float) (y - options.startY()) / Math.max(80, 500 - options.startY()), 0, 1);
    float fair = 2f * climb;
    return fair + (3f - fair) * Math.clamp(snow, 0, 1);
  }

  static float weight(float position, int index) {
    float distance = Math.abs(position - index);
    // Flat portions leave just one channel running between blends.
    if (distance <= .20f) return 1;
    if (distance >= .80f) return 0;
    return (float) Math.cos(Math.PI * .5 * DiveLight.smooth((distance - .20f) / .60f));
  }

  private static void wind(Minecraft mc, double y) {
    var options = VerticalRender.wind();
    float power = strength(y, options) * exposure;
    if (power <= 0
        || mc.options.getSoundSourceVolume(SoundSource.AMBIENT) <= 0
        || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0) {
      if (active) stopWind(mc);
      return;
    }
    var sounds = mc.getSoundManager();
    float target = band(y, options, storm);
    if (!active) {
      position = target;
      active = true;
      next = 220 + gusts.nextInt(340);
    }
    // Limit rapid changes after teleportation and when a storm begins.
    position += Math.clamp(target - position, -.032f, .032f);
    boolean verify = --retry <= 0;
    if (verify) retry = 40;
    float steady = power * (.32f + .08f * storm);
    for (int i = 0; i < layers.length; i++) {
      float gain = weight(position, i) * steady;
      WindSound layer = layers[i];
      if (gain <= 0) {
        if (layer != null) {
          sounds.stop(layer);
          layers[i] = null;
        }
        continue;
      }
      if (layer == null || (verify && !sounds.isActive(layer))) {
        if (layer != null) sounds.stop(layer);
        layers[i] = layer = new WindSound(LOOPS[i], true, 1f, gain);
        sounds.play(layer);
      }
      layer.gain = gain;
    }
    float burst = power * (.42f + .12f * storm);
    if (--next <= 0) {
      int choice = gusts.nextInt(lastGust < 0 ? GUSTS.length : GUSTS.length - 1);
      if (choice >= lastGust && lastGust >= 0) choice++;
      lastGust = choice;
      current = new WindSound(GUSTS[choice], false, .91f + .16f * gusts.nextFloat(), burst);
      sounds.play(current);
      next = 900 + gusts.nextInt(1501);
    }
    if (current != null) current.gain = burst;
  }

  private static boolean dry(Camera camera) {
    return world != null
        && camera.isInitialized()
        && camera.getEntity() != null
        && camera.getEntity().level() == world
        && camera.getPosition().y >= 144
        && camera.getFluidInCamera() == FogType.NONE;
  }

  private static final SoundEvent SHELTER = sound("shelter"),
      RUMBLE = sound("rumble"),
      CRACK = sound("glacier"),
      AVALANCHE = sound("avalanche");
  private static WindSound indoor, call;
  private static int rumbleDelay, squallDelay, squallTicks, indoorRetry;
  private static float white, valley, basin, exposure = 1, open = 1;
  private static int surveyDelay, calls, highWalls, waterfallScan, waterfallDelay;
  private static final int[] X = {-1, -1, -1, 0, 0, 1, 1, 1}, Z = {0, -1, 1, -1, 1, -1, 1, 0};

  // The snow blows east. Sample the upwind ridge and opposed walls twice per second.
  private static void survey(BlockPos p, int floor) {
    if (--surveyDelay <= 0) {
      surveyDelay = 10;
      int walls = 0, falls = 0;
      float lee = 0;
      if (p.getY() >= 63) {
        for (int i = 0; i < X.length; i++) {
          int h = roof(world, p.getX() + X[i] * 32, p.getZ() + Z[i] * 32);
          if (h == UNKNOWN) continue;
          if (h > p.getY() + 14) walls |= 1 << i;
          if (h < floor - 18) falls++;
          if (i < 3) lee += DiveLight.smooth((h - p.getY() + 3) / 24f);
        }
      }
      highWalls = Integer.bitCount(walls);
      float crest = DiveLight.smooth((falls - 2) / 4f) * DiveLight.smooth((floor - 154) / 90f);
      open = (1 - .21f * lee) * (1 + .18f * crest);
      boolean enclosed = (walls & Integer.reverse(walls) >>> 24) != 0;
      basin =
          enclosed && p.getY() < 330
              ? DiveLight.smooth((p.getY() - 61) / 12f)
                  * DiveLight.smooth((36 + floor - p.getY()) / 32f)
              : 0;
    }
    exposure += (open - exposure) * .065f;
    float dawn = 1 - Math.abs((world.getDayTime() % 24000L) - 12000f) / 12000f;
    float amount =
        basin * (.09f + .64f * DiveLight.smooth(1 - dawn * 5) + .23f * world.getRainLevel(1));
    valley += (amount - valley) * .04f;
    if (valley < .001f) valley = 0;
  }

  // Small streamers along exposed faces of the active cloud deck.
  private static void streamers(Minecraft mc, Camera camera) {
    if (tick % 6 != 0
        || mc.options.particles().get() != ParticleStatus.ALL
        || mc.options.getCloudsType() == CloudStatus.OFF) return;
    var pos = camera.getPosition();
    float base = world.effects().getCloudHeight();
    if (!Float.isFinite(base) || pos.y < 126) return;
    // A small traveling wisp between walls, even clear of the cloud deck.
    if (highWalls >= 2 && tick % 12 == 0) {
      double wx = pos.x + (tick % 480) * .10 - 24;
      double wz = pos.z + 16 * Math.cos(tick * .009);
      double wy = pos.y + 7 + 2 * Math.sin(tick * .017);
      int h = roof(world, (int) Math.floor(wx), (int) Math.floor(wz));
      if (h != UNKNOWN && wy > h + 2)
        world.addParticle(ParticleTypes.CLOUD, wx, wy, wz, .07, .002, .004);
    }
    double y = base + offset(pos.y, base) + gusts.nextDouble() * 8 - 4;
    if (Math.abs(y - pos.y) > 44) return;
    double x = pos.x + gusts.nextDouble() * 60 - 30, z = pos.z + gusts.nextDouble() * 60 - 30;
    int top = roof(world, (int) Math.floor(x), (int) Math.floor(z));
    if (top == UNKNOWN || y < top + 1 || y > top + 8) return;
    world.addParticle(ParticleTypes.CLOUD, x, y, z, .09 * exposure, .002, 0);
  }

  private static final int UNKNOWN = Integer.MIN_VALUE;
  // Per-client, short-lived column heights only. Never retain chunks or request new ones.
  private static final int[] heights = new int[256], validUntil = new int[256];
  private static final long[] locations = new long[256];
  private static int tick;

  private static final Random vents = new Random();

  private static void vent(Minecraft mc, BlockPos p) {
    if (p.getY() < 145
        || mc.options.particles().get() == ParticleStatus.MINIMAL
        || tick % (mc.options.particles().get() == ParticleStatus.DECREASED ? 12 : 4) != 0) return;
    int x = p.getX() + vents.nextInt(25) - 12, z = p.getZ() + vents.nextInt(25) - 12;
    int y = roof(world, x, z);
    if (y < 140 || Math.abs(y - p.getY()) > 26) return;
    BlockPos loc = new BlockPos(x, y, z);
    var block = world.getBlockState(loc);
    if (!(block.is(Blocks.MAGMA_BLOCK) || block.is(Blocks.LAVA) || block.is(Blocks.BASALT))) return;
    if (!world.getBlockState(loc.below(2)).is(Blocks.BASALT)) return;
    if (block.is(Blocks.BASALT))
      world.addParticle(ParticleTypes.ASH, x + .5, y + 1.6, z + .5, .01, .02, 0);
    else
      world.addParticle(
          vents.nextBoolean() ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CLOUD,
          x + .5,
          y + 1.1,
          z + .5,
          .01,
          .065,
          0);
  }

  private static int roof(ClientLevel level, int x, int z) {
    int i = (x * 67 + z * 13) & 255;
    long k = ((long) x << 32) ^ (z & 0xffffffffL);
    if (validUntil[i] > tick && locations[i] == k) return heights[i];
    var chunk = LoadedChunks.at(level, x, z);
    if (chunk == null) return UNKNOWN;
    validUntil[i] = tick + 5;
    locations[i] = k;
    return heights[i] = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, x & 15, z & 15);
  }

  private static void inside(Minecraft mc, double y, Atmosphere options) {
    float volume = strength(y, VerticalRender.wind()) * options.shelter() * .0032f;
    if (volume <= 0
        || mc.options.getSoundSourceVolume(SoundSource.AMBIENT) <= 0
        || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0) {
      stopIndoor(mc);
      return;
    }
    var sounds = mc.getSoundManager();
    if (indoor == null || (--indoorRetry <= 0 && !sounds.isActive(indoor))) {
      stopIndoor(mc);
      indoor = new WindSound(SHELTER, true, .96f, volume);
      sounds.play(indoor);
    }
    if (indoorRetry <= 0) indoorRetry = 40;
    indoor.gain = volume;
  }

  private static void stopIndoor(Minecraft mc) {
    if (indoor != null) mc.getSoundManager().stop(indoor);
    indoor = null;
    indoorRetry = 0;
  }

  // Only inspect nearby ice when a call is actually due.
  private static boolean iceNearby(BlockPos camera) {
    var probe = new BlockPos.MutableBlockPos();
    for (int x = camera.getX() - 12; x <= camera.getX() + 12; x += 4)
      for (int z = camera.getZ() - 12; z <= camera.getZ() + 12; z += 4) {
        int y = roof(world, x, z);
        if (y == UNKNOWN || Math.abs(y - camera.getY()) > 36) continue;
        var chunk = LoadedChunks.at(world, x, z);
        if (chunk == null) continue;
        var b = chunk.getBlockState(probe.set(x, y, z));
        if (b.is(Blocks.PACKED_ICE) || b.is(Blocks.BLUE_ICE)) return true;
      }
    return false;
  }

  private static void ambience(Minecraft mc, BlockPos p, Atmosphere options, boolean cold) {
    if (options.ambience() == 0
        || p.getY() < 180
        || mc.options.getSoundSourceVolume(SoundSource.AMBIENT) <= 0
        || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0) {
      stopCall(mc);
      return;
    }
    if (rumbleDelay == 0) rumbleDelay = 600 + gusts.nextInt(901);
    float volume = options.ambience() * .0031f * Math.min(1, exposure);
    if (--rumbleDelay <= 0) {
      boolean ice = iceNearby(p);
      boolean slide = cold && ++calls % 3 == 0;
      if (call != null) mc.getSoundManager().stop(call);
      call =
          new WindSound(
              slide ? AVALANCHE : ice ? CRACK : RUMBLE,
              false,
              .87f + .17f * gusts.nextFloat(),
              volume);
      mc.getSoundManager().play(call);
      rumbleDelay = 1800 + gusts.nextInt(2401);
    }
    if (call != null) call.gain = volume;
  }

  private static void stopCall(Minecraft mc) {
    if (call != null) mc.getSoundManager().stop(call);
    call = null;
    rumbleDelay = 0;
  }

  static float squall(int remaining, float storm, int intensity) {
    if (remaining <= 0 || intensity == 0) return 0;
    return DiveLight.smooth(Math.min(remaining, 240 - remaining) / 60f)
        * DiveLight.smooth((storm - .78f) / .19f)
        * intensity
        * .01f;
  }

  private static void weather(Atmosphere opts) {
    if (storm < .78f || opts.whiteout() == 0) {
      squallTicks = squallDelay = 0;
      white = opts.whiteout() == 0 ? 0 : Math.max(0, white - .024f);
      return;
    }
    if (squallTicks == 0) {
      if (squallDelay == 0) squallDelay = 420 + gusts.nextInt(781);
      if (--squallDelay <= 0) {
        squallTicks = 240;
        squallDelay = 1300 + gusts.nextInt(1701);
      }
    }
    white += Math.clamp(squall(squallTicks, storm, opts.whiteout()) - white, -.026f, .032f);
    if (squallTicks > 0) squallTicks--;
  }

  private static void drift(Minecraft mc, Camera camera, Atmosphere opts, boolean cold) {
    if (!cold || opts.snow() == 0 || mc.options.particles().get() == ParticleStatus.MINIMAL) return;
    boolean sparse = mc.options.particles().get() == ParticleStatus.DECREASED;
    var pos = camera.getPosition();
    double t = world.getGameTime() * .017;
    double dx = exposure * (.18 + .06 * Math.sin(t) + .20 * storm), dz = .08 * Math.cos(t * .65);
    double density = opts.snow() * .01 * (sparse ? .45 : 1);
    int attempts = (int) ((.82 + storm * 7 + white * 3) * exposure * density + gusts.nextDouble());
    for (int i = 0; i < attempts; i++) {
      double x = pos.x + gusts.nextDouble() * 20 - 11, z = pos.z + gusts.nextDouble() * 18 - 9;
      double ax = x - pos.x, az = z - pos.z;
      if (ax * ax + az * az > 100
          || ax * camera.getLookVector().x + az * camera.getLookVector().z < -3) continue;
      int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
      int ground = roof(world, bx, bz);
      if (ground == UNKNOWN) continue;
      boolean low = storm < .03f || i % 3 == 0;
      double y =
          low ? ground + 1.12 + gusts.nextDouble() * .67 : pos.y + gusts.nextDouble() * 8 - 2;
      if (y < ground + 1 || Math.abs(y - pos.y) > 7) continue;
      var chunk = LoadedChunks.at(world, bx, bz);
      if (chunk == null) continue;
      if (low) {
        var b = chunk.getBlockState(new BlockPos(bx, ground, bz));
        if (!b.is(Blocks.SNOW)
            && !b.is(Blocks.SNOW_BLOCK)
            && !b.is(Blocks.PACKED_ICE)
            && !b.is(Blocks.BLUE_ICE)) continue;
      }
      var flake = mc.particleEngine.createParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0, 0, 0);
      if (flake != null) flake.setParticleSpeed(dx, low ? .026 : -.025, dz);
    }
  }

  // Scan twelve loaded surface positions twice per second. A flowing lip must have
  // a falling column beneath it, so ordinary river surfaces remain quiet.
  private static void waterfall(BlockPos p, Atmosphere options) {
    if (waterfallDelay > 0) { waterfallDelay--; return; }
    if (tick % 10 != 0 || p.getY() < 64 || options.ambience() <= 0) return;
    var q = new BlockPos.MutableBlockPos();
    for (int n = 0; n < 12; n++) {
      waterfallScan = (waterfallScan + 89) % 441;
      int dx = (waterfallScan % 21 - 10) * 2, dz = (waterfallScan / 21 - 10) * 2;
      int x = p.getX() + dx, z = p.getZ() + dz;
      int y = roof(world, x, z);
      if (y == UNKNOWN || y <= 66 || Math.abs(y - p.getY()) > 16) continue;
      var chunk = LoadedChunks.at(world, x, z);
      if (chunk == null) continue;
      var lip = chunk.getFluidState(q.set(x, y, z));
      if (lip.isSource() || !lip.is(net.minecraft.tags.FluidTags.WATER)) continue;
      var below = chunk.getFluidState(q.set(x, y - 2, z));
      if (!below.is(net.minecraft.tags.FluidTags.WATER)
          || !below.getValue(net.minecraft.world.level.material.FlowingFluid.FALLING)) continue;
      world.playLocalSound(x + .5, y - 2, z + .5, net.minecraft.sounds.SoundEvents.WATER_AMBIENT,
          SoundSource.AMBIENT, 1.5f * options.ambience() * .01f, .63f, false);
      waterfallDelay = 55 + gusts.nextInt(36);
      return;
    }
  }

  private static void tick(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    if (world != mc.level) {
      if (world != null) stop(mc);
      world = null;
      if (!VerticalRender.applies(mc.level) || !Depth.compact(mc.level)) return;
      world = mc.level;
      stop(mc);
    }
    if (world == null || mc.isPaused()) return;
    Camera camera = mc.gameRenderer.getMainCamera();
    tick++;
    if (!dry(camera) || mc.player == null || !mc.player.isAlive()) {
      if (valley > 0
          || basin > 0
          || clear > 0
          || storm > 0
          || active
          || indoor != null
          || call != null
          || rumbleDelay > 0) stop(mc);
      return;
    }
    var pos = camera.getPosition();
    var p = camera.getBlockPosition();
    var options = Atmosphere.current();
    int top = roof(world, p.getX(), p.getZ());
    if (top == UNKNOWN) {
      stop(mc);
      return;
    }
    if (top >= p.getY()) {
      if (active) stopWind(mc);
      stopCall(mc);
      clear = storm = white = valley = basin = 0;
      surveyDelay = 0;
      squallTicks = squallDelay = 0;
      inside(mc, pos.y, options);
      return;
    }
    vent(mc, p);
    if (indoor != null) stopIndoor(mc);
    clear = DiveLight.smooth((float) ((pos.y - 160) / 260));
    var biome = world.getBiome(p);
    boolean cold =
        biome.is(terra.Strata.HIGH_PEAKS)
            || biome.is(Biomes.JAGGED_PEAKS)
            || biome.is(Biomes.FROZEN_PEAKS)
            || biome.is(Biomes.SNOWY_SLOPES);
    float target = cold ? world.getRainLevel(1) * (.70f + .30f * world.getThunderLevel(1)) : 0;
    storm += (target - storm) * .09f;
    if (storm < .001f) storm = 0;
    survey(p, top);
    weather(options);
    streamers(mc, camera);
    drift(mc, camera, options, cold);
    ambience(mc, p, options, cold);
    waterfall(p, options);
    wind(mc, pos.y);
  }

  public static double offset(double y, double base) {
    return y < base + 68 ? 0 : y < base + 204 ? 136 : 272;
  }

  public static float opacity(double y, double base) {
    double between = Math.min(Math.abs(y - base - 68), Math.abs(y - base - 204));
    return DiveLight.smooth((float) (between / 15));
  }

  static float haze(double y, double base) {
    return DiveLight.smooth((float) (1 - Math.abs(y - base - offset(y, base) - 2) / 15));
  }

  private static float mist(Camera camera) {
    if (Minecraft.getInstance().options.getCloudsType() == CloudStatus.OFF) return 0;
    float base = world.effects().getCloudHeight();
    return Float.isFinite(base) ? Math.max(valley, haze(camera.getPosition().y, base)) : 0;
  }

  private static boolean visible(Camera camera) {
    if ((clear <= 0 && storm <= 0 && white <= 0 && valley <= 0)
        || !dry(camera)
        || NetherView.cavern()
        || NetherView.active()) return false;
    if (camera.getEntity() instanceof LivingEntity e
        && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return false;
    return !Minecraft.getInstance().gui.getBossOverlay().shouldCreateWorldFog();
  }

  static float start(float near, float far, float air, float cloud, float snow) {
    float f = near + (far - near) * .65f * air;
    return f * (1 - .62f * cloud) * (1 - .78f * snow);
  }

  // DH can turn off vanilla fog entirely. Adjust only its per-frame copy.
  static float horizon(float from, float end) {
    if (world == null || end <= from || (clear <= 0 && storm <= 0 && white <= 0 && valley <= 0))
      return from;
    var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
    if (!visible(camera)) return from;
    float adjusted = distantStart(from, end, clear, mist(camera), storm);
    return adjusted * (1 - white);
  }

  static float squallDistance(float amount) {
    return amount <= 0 ? Float.POSITIVE_INFINITY : 12 + 12 / amount;
  }

  public static float stormFog() {
    if (world == null || white <= 0) return 0;
    return visible(Minecraft.getInstance().gameRenderer.getMainCamera()) ? white : 0;
  }

  static float distantStart(float from, float end, float air, float cloud, float snow) {
    float thin = from + (end - from) * .24f * air;
    return thin - Math.max(0, thin) * Math.max(.48f * cloud, .70f * snow);
  }

  private static void fog(ViewportEvent.RenderFog e) {
    if (e.isCanceled()
        || e.getType() != FogType.NONE
        || e.getMode() != FogRenderer.FogMode.FOG_TERRAIN
        || !visible(e.getCamera())) return;
    float near = e.getNearPlaneDistance(), far = e.getFarPlaneDistance();
    if (white > 0) {
      float cap = squallDistance(white);
      far = Math.min(far, cap);
      near = Math.min(near, far * (.60f - .52f * white));
      e.setFarPlaneDistance(far);
    }
    if (near < 0 || near >= far || far > 16384) return;
    e.setNearPlaneDistance(
        start(near, far, clear, mist(e.getCamera()), storm) * (1 - .72f * white));
    e.setCanceled(true);
  }

  private static void color(ViewportEvent.ComputeFogColor e) {
    if (!visible(e.getCamera())) return;
    float amount = .42f * mist(e.getCamera()) + .28f * storm;
    if (amount <= 0 && white <= 0) return;
    var sky = world.getCloudColor(1);
    e.setRed(e.getRed() + ((float) sky.x - e.getRed()) * amount);
    e.setGreen(e.getGreen() + ((float) sky.y - e.getGreen()) * amount);
    e.setBlue(e.getBlue() + ((float) sky.z - e.getBlue()) * amount);
    float night = world.getTimeOfDay(1);
    float glow = .34f + .50f * Math.max(0, (float) Math.cos(night * Math.PI * 2));
    e.setRed(e.getRed() + (glow * .92f - e.getRed()) * white);
    e.setGreen(e.getGreen() + (glow * .97f - e.getGreen()) * white);
    e.setBlue(e.getBlue() + (glow - e.getBlue()) * white);
  }
}
