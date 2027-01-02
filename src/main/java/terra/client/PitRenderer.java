package terra.client;

import terra.internal.terracore.LoadedChunks;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import terra.ShaftSight;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/** Cached distant terrain, rebuilt on the client render thread from loaded heightmaps. */
final class PitRenderer {
  private static final Map<Long, Tile> cache = new HashMap<>();
  private static final List<Tile> order = new ArrayList<>();
  private static int epoch, cx, cz, distance, cursor, cut;
  private static final Matrix4f transform = new Matrix4f();

  static void register() {
    NeoForge.EVENT_BUS.addListener(PitRenderer::draw);
    NeoForge.EVENT_BUS.addListener(PitRenderer::logout);
  }

  private static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
    if (RenderSystem.isOnRenderThread()) clear();
    else Minecraft.getInstance().execute(PitRenderer::clear);
  }

  private static void clear() {
    for (var tile : order) tile.close();
    cache.clear();
    order.clear();
    cursor = 0;
  }

  private static final class Loaded implements PitMesh.Surface {
    final ClientLevel level;
    final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    LevelChunk last;

    Loaded(ClientLevel level) {
      this.level = level;
    }

    LevelChunk chunk(int x, int z) {
      if (last == null || last.getPos().x != (x >> 4) || last.getPos().z != (z >> 4))
        last = LoadedChunks.at(level, x, z);
      return last;
    }

    public int height(int x, int z) {
      var c = chunk(x, z);
      if (c == null || !c.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE)) return PitMesh.MISSING;
      int h = c.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
      return h < level.getMinBuildHeight() ? PitMesh.MISSING : h + 1;
    }

    public int color(int x, int y, int z) {
      var c = chunk(x, z);
      if (c == null) return 0x343444;
      pos.set(x, y, z);
      var state = c.getBlockState(pos);
      if (state.isAir()) return 0x222330;
      int rgb = state.getMapColor(c, pos).col;
      return rgb == 0 ? 0x575665 : rgb;
    }
  }

  private static final class Tile {
    final int x, z;
    final PitMesh mesh = new PitMesh();
    VertexBuffer buffer;
    AABB bounds;

    Tile(int x, int z) {
      this.x = x;
      this.z = z;
    }

    void close() {
      if (buffer != null) {
        buffer.close();
        buffer = null;
      }
    }

    void refresh(Loaded surface, int ceiling) {
      if (!mesh.sample(surface, x, z, ceiling)) return;
      bounds = new AABB(x, surface.level.getMinBuildHeight(), z, x + 64, ceiling, z + 64);
      try (var bytes = new ByteBufferBuilder(32768)) {
        var builder =
            new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int faces =
            mesh.emit(
                surface,
                x,
                z,
                ceiling,
                (a, b, c, rgb) -> builder.addVertex(a, b - .25f, c).setColor(rgb));
        if (faces == 0) {
          close();
          return;
        }
        if (buffer == null) buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        try {
          buffer.upload(builder.buildOrThrow());
        } finally {
          VertexBuffer.unbind();
        }
      }
    }
  }

  // Preserve overlapping buffers as the view moves. Populate from the camera outward.
  static void arrange(int x, int z, int d, int floor) {
    cx = x;
    cz = z;
    distance = d;
    cut = floor;
    cursor = 0;
    order.clear();
    int r = (d + 3) / 4 + 1;
    for (int i = x - r; i <= x + r; i++)
      for (int j = z - r; j <= z + r; j++) {
        long key = ChunkPos.asLong(i, j);
        var tile = cache.remove(key);
        if (tile == null) tile = new Tile(i * 64, j * 64);
        order.add(tile);
      }
    for (var tile : cache.values()) tile.close();
    cache.clear();
    for (var tile : order) cache.put(ChunkPos.asLong(tile.x >> 6, tile.z >> 6), tile);
    order.sort(
        Comparator.comparingInt(
            t -> {
              int dx = (t.x >> 6) - x, dz = (t.z >> 6) - z;
              return dx * dx + dz * dz;
            }));
  }

  private static void draw(RenderLevelStageEvent event) {
    if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
    if (epoch != ShaftSight.epoch || !ShaftSight.adaptive) {
      if (!order.isEmpty()) clear();
      epoch = ShaftSight.epoch;
    }
    if (!ShaftSight.adaptive) return;
    var mc = Minecraft.getInstance();
    var level = mc.level;
    if (level == null || ShaftSight.floor <= level.getMinBuildHeight()) {
      if (!order.isEmpty()) clear();
      return;
    }
    var cam = event.getCamera();
    if (cam.getFluidInCamera() != FogType.NONE
        || cam.getEntity() instanceof LivingEntity e
            && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return;
    var p = cam.getPosition();
    int x = cam.getBlockPosition().getX() >> 6, z = cam.getBlockPosition().getZ() >> 6;
    int d = Math.min(32, mc.options.getEffectiveRenderDistance());
    if (order.isEmpty() || x != cx || z != cz || distance != d || cut != ShaftSight.floor)
      arrange(x, z, d, ShaftSight.floor);
    var surface = new Loaded(level);
    // Spend at most one small batch per frame. Each sweep also picks up block changes.
    long until = System.nanoTime() + 750000;
    for (int i = 0; i < 5; i++) {
      var tile = order.get(cursor++);
      // Include a floor block directly underneath the last native section.
      tile.refresh(surface, cut + 1);
      if (cursor == order.size()) {
        cursor = 0;
        break;
      }
      if (System.nanoTime() >= until) break;
    }
    var shader = GameRenderer.getPositionColorShader();
    if (shader == null) return;
    var old = RenderSystem.getShaderColor();
    float r = old[0], g = old[1], b = old[2], a = old[3];
    float day = 1 - level.getSkyDarken() * .047f;
    RenderSystem.enableDepthTest();
    RenderSystem.depthMask(true);
    RenderSystem.setShaderColor(day, day, Math.min(1, day + .06f), 1);
    try {
      for (var tile : order) {
        if (tile.buffer == null || !event.getFrustum().isVisible(tile.bounds)) continue;
        double dx = Math.max(0, Math.abs(tile.x + 32 - p.x) - 32),
            dz = Math.max(0, Math.abs(tile.z + 32 - p.z) - 32);
        if (dx * dx + dz * dz > d * d * 256) continue;
        transform
            .set(event.getModelViewMatrix())
            .translate((float) (tile.x - p.x), (float) -p.y, (float) (tile.z - p.z));
        tile.buffer.bind();
        tile.buffer.drawWithShader(transform, event.getProjectionMatrix(), shader);
      }
    } finally {
      VertexBuffer.unbind();
      RenderSystem.setShaderColor(r, g, b, a);
    }
  }

  private PitRenderer() {}
}
