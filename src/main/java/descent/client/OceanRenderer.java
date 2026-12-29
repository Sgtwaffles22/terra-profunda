package descent.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import descent.*;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.lang.ref.WeakReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.FogType;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/** Depth-tested sky blocker followed by a single back-to-front tint batch. */
public final class OceanRenderer implements VerticalWindow.Ocean {
  private record Cell(WeakReference<LevelChunk> chunk, OceanMask mask, long stamp) {}

  private final Long2ObjectOpenHashMap<Cell> cells = new Long2ObjectOpenHashMap<>();
  private final Matrix4f transform = new Matrix4f();
  private WeakReference<ClientLevel> world = new WeakReference<>(null);
  private VertexBuffer solid, tint;
  private OceanMask.Visibility view = OceanMask.Visibility.DEFAULT;

  public int keepFrom() {
    return view.keep();
  }

  static OceanRenderer instance;
  private long lastLead;
  private int originX, originZ, cursor, version, cx, cz, radius;
  private boolean dirty, active;
  private long lastScan = Long.MIN_VALUE;
  // Every prefix ending at (2r+1)^2 covers exactly the square of radius r.
  private static final long[] ORDER = new long[65 * 65];

  static {
    int i = 1;
    for (int r = 1; r <= 32; r++)
      for (int k = -r; k < r; k++) {
        ORDER[i++] = ChunkPos.asLong(k, -r);
        ORDER[i++] = ChunkPos.asLong(r, k);
        ORDER[i++] = ChunkPos.asLong(-k, r);
        ORDER[i++] = ChunkPos.asLong(-r, -k);
      }
  }

  static void register() {
    var renderer = new OceanRenderer();
    instance = renderer;
    VerticalRender.ocean = renderer;
    NeoForge.EVENT_BUS.addListener(renderer::draw);
    NeoForge.EVENT_BUS.addListener(renderer::logout);
  }

  private void logout(ClientPlayerNetworkEvent.LoggingOut e) {
    if (RenderSystem.isOnRenderThread()) clear();
    else Minecraft.getInstance().execute(this::clear);
  }

  private void clear() {
    if (solid != null) solid.close();
    if (tint != null) tint.close();
    solid = tint = null;
    world.clear();
    cells.clear();
    lastScan = Long.MIN_VALUE;
    radius = cursor = 0;
    dirty = active = false;
    version++;
  }

  public int revision() {
    return version;
  }

  private boolean full(int x, int z) {
    var c = cells.get(ChunkPos.asLong(x, z));
    return c != null && c.mask == OceanMask.FULL;
  }

  public boolean hidden(int x, int z) {
    // Keep a native border along shores, shafts, holes and unloaded chunks.
    return active
        && full(x, z)
        && full(x - 1, z)
        && full(x + 1, z)
        && full(x, z - 1)
        && full(x, z + 1);
  }

  private void update(ClientLevel level, int x, int z, long tick) {
    var key = ChunkPos.asLong(x, z);
    var chunk = level.getChunkSource().getChunkNow(x, z);
    var old = cells.get(key);
    if (chunk == null) {
      if (old != null) {
        cells.remove(key);
        dirty |= old.mask != OceanMask.EMPTY;
        if (old.mask == OceanMask.FULL) version++;
      }
      return;
    }
    long stamp = OceanMask.revision(chunk, tick, view);
    if (old != null && old.chunk.refersTo(chunk) && stamp == old.stamp) return;
    var next = OceanMask.scan(chunk, view);
    var previous = old == null ? OceanMask.EMPTY : old.mask;
    if (!next.same(previous)) {
      dirty = true;
      if (previous == OceanMask.FULL || next == OceanMask.FULL) version++;
    }
    cells.put(key, new Cell(new WeakReference<>(chunk), next, stamp));
  }

  private void rebuild(int x, int z) {
    dirty = false;
    originX = x * 16;
    originZ = z * 16;
    solid = upload(solid, 0, 1);
    tint = upload(tint, 1, OceanMask.LAYERS);
  }

  private VertexBuffer upload(VertexBuffer buffer, int first, int end) {
    try (var bytes = new ByteBufferBuilder(16384)) {
      var builder =
          new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      // All faces are horizontal, with the camera above them. Sorting by
      // layer once at upload time works for every viewing angle.
      for (int layer = first; layer < end; layer++) {
        int color = view.colorAt(layer);
        float height = view.y(layer) + .5f;
        OceanMask.Faces faces =
            (a, b, c, d) -> {
              builder.addVertex(a, height, b).setColor(color);
              builder.addVertex(a, height, d).setColor(color);
              builder.addVertex(c, height, d).setColor(color);
              builder.addVertex(c, height, b).setColor(color);
            };
        for (var it = cells.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
          var entry = it.next();
          var mask = entry.getValue().mask;
          if (mask == OceanMask.EMPTY) continue;
          long key = entry.getLongKey();
          mask.emit(
              layer, ChunkPos.getX(key) * 16 - originX, ChunkPos.getZ(key) * 16 - originZ, faces);
        }
      }
      var mesh = builder.build();
      if (mesh == null) {
        if (buffer != null) buffer.close();
        return null;
      }
      if (buffer == null) buffer = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
      buffer.bind();
      try {
        buffer.upload(mesh);
        return buffer;
      } finally {
        VertexBuffer.unbind();
      }
    }
  }

  private void draw(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
    var mc = Minecraft.getInstance();
    var level = mc.level;
    if (!world.refersTo(level)) {
      clear();
      world = new WeakReference<>(level);
    }
    var camera = event.getCamera();
    var pos = camera.getPosition();
    boolean enabled =
        level != null
            && Depth.hadal(level)
            && VerticalRender.applies(level)
            && OceanMask.above(pos.y, camera.getFluidInCamera() == FogType.NONE);
    if (active != enabled) {
      active = enabled;
      version++;
    }
    // Begin restoring geometry as soon as the camera enters water. A small
    // residual tint fades across the first four blocks of a dive.
    if (!enabled) {
      if (level != null && tint != null && camera.getFluidInCamera() == FogType.WATER && pos.y > 59)
        render(event, level, false);
      return;
    }
    if (lastScan != level.getGameTime()) {
      var next = VerticalRender.visibility();
      if (!next.equals(view)) {
        clear();
        world = new WeakReference<>(level);
        active = true;
        view = next;
      }
    }
    int x = camera.getBlockPosition().getX() >> 4, z = camera.getBlockPosition().getZ() >> 4;
    int r = Math.min(32, mc.options.getEffectiveRenderDistance());
    long tick = level.getGameTime();
    if (x != cx || z != cz || radius != r) {
      if (radius != r || Math.abs(cx - x) > 1 || Math.abs(cz - z) > 1) cursor = 0;
      cx = x;
      cz = z;
      radius = r;
      for (var it = cells.long2ObjectEntrySet().fastIterator(); it.hasNext(); ) {
        var e = it.next();
        long k = e.getLongKey();
        if (Math.abs(ChunkPos.getX(k) - x) > r || Math.abs(ChunkPos.getZ(k) - z) > r) {
          dirty |= e.getValue().mask != OceanMask.EMPTY;
          if (e.getValue().mask == OceanMask.FULL) version++;
          it.remove();
        }
      }
      lastScan = Long.MIN_VALUE;
    }
    // Always cover the view straight down first. Sweep distant loaded columns
    // in bounded batches. Never force a chunk load or scan to the world floor.
    if (tick != lastScan) {
      lastScan = tick;
      for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) update(level, x + i, z + j, tick);
    }
    int width = 2 * r + 1, total = width * width;
    // Favor looking down. Limit updates while moving across the surface,
    // without changing the 3x3 immediately beneath the camera.
    int budget = camera.getXRot() > 42 ? 18 : camera.getXRot() < -10 ? 4 : 10;
    // Refresh a small patch ahead of a moving camera before sweeping the remaining ring.
    if (tick != lastLead && camera.getEntity() != null) {
      lastLead = tick;
      var motion = camera.getEntity().getDeltaMovement();
      if (motion.horizontalDistanceSqr() > .04) {
        int leadX = x + (int) Math.round(motion.x * 3 / Math.sqrt(motion.horizontalDistanceSqr()));
        int leadZ = z + (int) Math.round(motion.z * 3 / Math.sqrt(motion.horizontalDistanceSqr()));
        if (r >= 3) update(level, leadX, leadZ, tick);
      }
    }
    for (int i = 0; i < Math.min(total, budget); i++) {
      long k = ORDER[cursor];
      cursor = (cursor + 1) % total;
      update(level, x + ChunkPos.getX(k), z + ChunkPos.getZ(k), tick);
    }
    if (dirty) rebuild(x, z);
    render(event, level, true);
  }

  private void render(RenderLevelStageEvent event, ClientLevel level, boolean above) {
    var pos = event.getCamera().getPosition();
    var shader = GameRenderer.getPositionColorShader();
    if ((solid == null && tint == null) || shader == null) return;
    float day = 1 - level.getSkyDarken() * .047f;
    var old = RenderSystem.getShaderColor();
    float red = old[0], green = old[1], blue = old[2], alpha = old[3];
    RenderSystem.enableDepthTest();
    RenderSystem.depthMask(true);
    RenderSystem.setShaderColor(day, day, day, 1);
    transform
        .set(event.getModelViewMatrix())
        .translate((float) (originX - pos.x), (float) -pos.y, (float) (originZ - pos.z));
    try {
      if (above && solid != null) {
        RenderSystem.disableBlend();
        solid.bind();
        solid.drawWithShader(transform, event.getProjectionMatrix(), shader);
      }
      if (tint != null) {
        // The fade must never occlude the actual translucent water pass.
        RenderSystem.setShaderColor(
            day, day, day, view.strength(pos.y, event.getCamera().getXRot()));
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        tint.bind();
        tint.drawWithShader(transform, event.getProjectionMatrix(), shader);
      }
    } finally {
      VertexBuffer.unbind();
      RenderSystem.depthMask(true);
      RenderSystem.disableBlend();
      RenderSystem.setShaderColor(red, green, blue, alpha);
    }
  }
}
