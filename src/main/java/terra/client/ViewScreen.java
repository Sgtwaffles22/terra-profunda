package terra.client;

import terra.internal.terracore.LoadedChunks;
import com.mojang.blaze3d.shaders.FogShape;
import terra.FogOptions;
import terra.NetherView;
import terra.OceanMask;
import terra.ShaftSight;
import terra.VerticalRender;
import terra.VerticalRender.Dive;
import terra.VerticalRender.Range;
import terra.VerticalRender.Wind;
import java.util.function.IntConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Stage edits locally so a drag never rebuilds the terrain renderer. */
public final class ViewScreen extends TerraScreen {
  private static KeyMapping shortcut;
  private final Screen parent;

  terra.HorizonOptions horizons = terra.HorizonOptions.current();
  private OceanMask.Visibility water = VerticalRender.visibility();
  private Dive dive = VerticalRender.dive();
  terra.Atmosphere weather = terra.Atmosphere.current();
  Wind wind = VerticalRender.wind();
  FogOptions fog = FogOptions.current();
  Range range = VerticalRender.current();
  private int left, top, frameY, frameHeight;
  private boolean landscape;
  private Button diveToggle, callsToggle, verticalLink, fogLink, horizonLink, windLink;

  @Override
  Mark icon(AbstractButton b) {
    if (b == diveToggle) return Mark.WATER;
    if (b == callsToggle) return Mark.SOUND;
    if (b == verticalLink) return Mark.DEPTH;
    if (b == fogLink) return Mark.MIST;
    if (b == horizonLink) return Mark.PEAK;
    if (b == windLink) return Mark.WIND;
    return Mark.NONE;
  }

  private static final int GOLD = 0xffffc47a, TEAL = 0xff87ead6;

  public static void register(IEventBus bus, ModContainer container) {
    container.registerExtensionPoint(
        IConfigScreenFactory.class, (mod, parent) -> new ViewScreen(parent));
    PitRenderer.register();
    Horizons.register();
    OceanRenderer.register();
    OceanDive.register();
    AlpineWeather.register();
    WorldTypeMenu.register();
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, PauseShortcut::add);
    bus.addListener(ViewScreen::keys);
    NeoForge.EVENT_BUS.addListener(ViewScreen::tickKeys);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ViewScreen::background);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ViewScreen::terrainFog);
  }

  private static void keys(RegisterKeyMappingsEvent event) {
    shortcut = new KeyMapping("key.terra.view", -1, "key.categories.misc");
    event.register(shortcut);
  }

  private static final BlockPos.MutableBlockPos overhead = new BlockPos.MutableBlockPos();

  static boolean dryCavern(int y, FogType fluid, int roof, int skyLight, boolean rockCover) {
    return fluid == FogType.NONE
        && skyLight == 0
        && roof > y
        && (y <= -64 || (roof - y >= 8 && rockCover));
  }

  // Above the old world floor, darkness alone would also select a tree canopy
  // or a roofed room. Require several consecutive layers of terrain overhead.
  private static boolean rockCover(ChunkAccess chunk, BlockPos p, int roof) {
    int run = 0;
    for (int y = roof; y > Math.max(p.getY(), roof - 32); --y) {
      var state = chunk.getBlockState(overhead.set(p.getX(), y, p.getZ()));
      if (state.is(BlockTags.BASE_STONE_OVERWORLD)
          || state.is(BlockTags.TERRACOTTA)
          || state.is(Blocks.SANDSTONE)
          || state.is(Blocks.RED_SANDSTONE)) {
        if (++run >= 4) return true;
      } else run = 0;
    }
    return false;
  }

  // Minecraft 1.21.1 Nether Wastes fog. Keep the cave backdrop black during vision effects.
  static int backdrop(boolean integrated, boolean impaired) {
    return integrated && !impaired ? 0x330808 : 0;
  }

  private static boolean impaired(net.minecraft.client.Camera camera) {
    return camera.getEntity() instanceof net.minecraft.world.entity.LivingEntity viewer
        && (viewer.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
            || viewer.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS));
  }

  // Vanilla clears the frame to the computed fog color before deciding whether
  // to draw the sky. The ceiling can be hundreds of blocks outside the mesh.
  private static void background(ViewportEvent.ComputeFogColor event) {
    NetherView.setCavern(false);
    var camera = event.getCamera();
    var level = Minecraft.getInstance().level;
    if (!camera.isInitialized()
        || !VerticalRender.applies(level)
        || camera.getEntity() == null
        || camera.getEntity().level() != level) return;
    var p = camera.getBlockPosition();
    if (p.getY() < level.getMinBuildHeight() || p.getY() >= level.getMaxBuildHeight()) return;
    var chunk = LoadedChunks.at(level, p);
    if (chunk == null) return;
    int roof = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX() & 15, p.getZ() & 15);
    if (roof <= p.getY()) return;
    var fluid = camera.getFluidInCamera();
    int sky = level.getBrightness(LightLayer.SKY, p);
    boolean cover =
        sky == 0
            && fluid == FogType.NONE
            && p.getY() > -64
            && roof - p.getY() >= 8
            && rockCover(chunk, p, roof);
    if (!dryCavern(p.getY(), fluid, roof, sky, cover)) return;
    NetherView.setCavern(true);
    int color = backdrop(NetherView.active(), impaired(camera));
    event.setRed((color >> 16 & 255) / 255f);
    event.setGreen((color >> 8 & 255) / 255f);
    event.setBlue((color & 255) / 255f);
  }

  private static void terrainFog(ViewportEvent.RenderFog event) {
    boolean underground = NetherView.cavern() || NetherView.active();
    if ((!ShaftSight.active && !underground)
        || event.isCanceled()
        || event.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN
        || event.getType() != FogType.NONE) return;
    var camera = event.getCamera();
    if (impaired(camera)) return;
    if (underground) {
      var options = FogOptions.current();
      if ((NetherView.active() ? options.nether() : options.caves()) == 0) return;
      var mc = Minecraft.getInstance();
      if (mc.gui.getBossOverlay().shouldCreateWorldFog()) return;
      double above = Double.POSITIVE_INFINITY;
      if (terra.Depth.hadal(mc.level) && !terra.Depth.separate(mc.level)) {
        above = camera.getPosition().y - (terra.Depth.netherTop(mc.level) + 1);
      }
      var fade =
          options.fade(
              NetherView.active(),
              above,
              mc.gameRenderer.getRenderDistance(),
              VerticalRender.current().sections());
      if (fade == null) return;
      event.setNearPlaneDistance(fade.start());
      event.setFarPlaneDistance(fade.end());
      event.setFogShape(FogShape.SPHERE);
    } else {
      // Keep the separate, opt-in long view down open shafts.
      float amount = ShaftSight.blend(camera.getXRot());
      if (amount <= 0) return;
      event.setNearPlaneDistance(
          ShaftSight.extend(event.getNearPlaneDistance(), amount, ShaftSight.far() - 160));
      event.setFarPlaneDistance(
          ShaftSight.extend(event.getFarPlaneDistance(), amount, ShaftSight.far()));
    }
    event.setCanceled(true);
  }

  private static void tickKeys(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    while (shortcut != null && shortcut.consumeClick()) {
      if (mc.screen == null && mc.player != null) mc.setScreen(new ViewScreen(null));
    }
  }

  private static Component text(String key, Object... args) {
    return Component.translatable("terra.view." + key, args);
  }

  ViewScreen(Screen parent) {
    super(text("title"));
    this.parent = parent;
  }

  protected void init() {
    landscape = height >= 288;
    frameHeight = landscape ? 282 : height >= 224 ? 216 : height >= 203 ? 198 : 180;
    frameY = (height - frameHeight) / 2;
    left = (width - 304) / 2;
    top = frameY + frameHeight - 180;
    addRenderableWidget(
            new Steps(
                left + 12,
                top + 22,
                138,
                14,
                (water.depth() - 48) / 8,
                n -> text("visibility", 48 + n * 8),
                n -> water = new OceanMask.Visibility(48 + n * 8, water.darkness())))
        .setTooltip(Tooltip.create(text("visibilityTip")));
    addRenderableWidget(
            new Steps(
                left + 154,
                top + 22,
                138,
                25,
                (water.darkness() - 25) / 5,
                n -> text("darkness", 25 + n * 5),
                n -> water = new OceanMask.Visibility(water.depth(), 25 + n * 5)))
        .setTooltip(Tooltip.create(text("darknessTip")));
    diveToggle =
        addRenderableWidget(
            Button.builder(
                    CommonComponents.optionStatus(text("diveFade"), dive.fade()),
                    b -> {
                      dive = new Dive(!dive.fade(), dive.calls());
                      b.setMessage(CommonComponents.optionStatus(text("diveFade"), dive.fade()));
                    })
                .bounds(left + 12, top + 45, 138, 20)
                .build());
    diveToggle.setTooltip(Tooltip.create(text("diveFadeTip")));
    callsToggle =
        addRenderableWidget(
            Button.builder(
                    CommonComponents.optionStatus(text("deepCalls"), dive.calls()),
                    b -> {
                      dive = new Dive(dive.fade(), !dive.calls());
                      b.setMessage(CommonComponents.optionStatus(text("deepCalls"), dive.calls()));
                    })
                .bounds(left + 154, top + 45, 138, 20)
                .build());
    callsToggle.setTooltip(Tooltip.create(text("deepCallsTip")));
    String value =
        range.sections() == 0
            ? "Renderer default"
            : range.fullDepth() && VerticalRender.shaftAvailable()
                ? "Full depth"
                : range.sections() + " sections";
    verticalLink = link("vertical", 0, 0, () -> minecraft.setScreen(new VerticalScreen(this)));
    verticalLink.setTooltip(Tooltip.create(Component.literal(value)));
    fogLink = link("fog", 1, 0, () -> minecraft.setScreen(new FogScreen(this)));
    windLink = link("weather", 0, 1, () -> minecraft.setScreen(new WeatherScreen(this)));
    horizonLink =
        link("horizons", 1, 1, () -> minecraft.setScreen(new HorizonScreen(this, horizons)));
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  water = OceanMask.Visibility.DEFAULT;
                  dive = Dive.DEFAULT;
                  fog = FogOptions.DEFAULT;
                  wind = Wind.DEFAULT;
                  weather = terra.Atmosphere.DEFAULT;
                  range = VerticalRender.DEFAULTS;
                  horizons = terra.HorizonOptions.DEFAULT;
                  rebuildWidgets();
                })
            .bounds(left + 12, top + 150, 90, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 107, top + 150, 90, 20)
            .build());
    addRenderableWidget(
                Button.builder(
                        CommonComponents.GUI_DONE,
                        b -> {
                          boolean rebuild = !range.equals(VerticalRender.current());
                          VerticalRender.save(range, water, dive, fog, wind, weather);
                          if (rebuild && VerticalRender.applies(minecraft.level))
                            minecraft.levelRenderer.allChanged();
                          horizons.save();
                          onClose();
                        })
                    .bounds(left + 202, top + 150, 90, 20)
                    .build())
            .active =
        VerticalRender.loaded();
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  private Button link(String key, int col, int row, Runnable open) {
    return addRenderableWidget(
        Button.builder(text("menu." + key), b -> open.run())
            .bounds(left + 12 + col * 142, top + 85 + row * 23, 138, 20)
            .build());
  }

  public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
    super.renderBackground(g, mx, my, delta);
    panel(g, left, frameY, 304, frameHeight);
    if (landscape) banner(g, left + 8, frameY + 7, 288, 96);
    else if (frameHeight > 180) {
      heading(g, title, left + 152, frameY + 9, 134, SAND);
      if (frameHeight >= 216)
        g.drawCenteredString(font, text("menu.tagline"), left + 152, frameY + 23, MUTED);
    }
    heading(
        g,
        frameHeight == 180 ? title : text("menu.ocean"),
        left + 152,
        top + 9,
        138,
        frameHeight == 180 ? SAND : FOAM);
    heading(g, text("menu.sight"), left + 152, top + 71, 138, FOAM);
    g.drawCenteredString(font, Horizons.status(), left + 152, top + 135, MUTED);
  }

  static final class Slider extends TerraScreen.Rail {
    private final boolean extra;
    private final IntConsumer change;
    private final int max;

    Slider(int x, int y, boolean extra, int initial, IntConsumer change) {
      super(
          x,
          y,
          260,
          20,
          Component.empty(),
          initial / (double) (extra ? VerticalRender.MAX_SHAFT : VerticalRender.MAX_RADIUS));
      this.extra = extra;
      this.change = change;
      max = extra ? VerticalRender.MAX_SHAFT : VerticalRender.MAX_RADIUS;
      setTooltip(Tooltip.create(text(extra ? "shaftTip" : "rangeTip")));
      setTooltipDelay(java.time.Duration.ofMillis(650));
      updateMessage();
    }

    private int count() {
      return (int) Math.round(value * max);
    }

    @Override
    protected void updateMessage() {
      int n = count();
      setMessage(
          extra && n == max
              ? text("full")
              : n == 0
                  ? text(extra ? "shaftOff" : "rangeOff")
                  : text(extra ? "shaft" : "range", n, n * 16));
    }

    @Override
    protected void applyValue() {
      int n = count();
      value = n / (double) max;
      change.accept(n);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
      if (active && (key == 262 || key == 263)) {
        value = Math.clamp(count() + (key == 262 ? 1 : -1), 0, max) / (double) max;
        applyValue();
        updateMessage();
        return true;
      }
      return super.keyPressed(key, scan, mods);
    }
  }
}
