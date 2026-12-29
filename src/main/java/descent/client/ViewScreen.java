package descent.client;

import descent.VerticalRender;
import descent.VerticalRender.Range;
import java.util.function.IntConsumer;
import descent.OceanMask;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Stage edits locally so a drag never rebuilds the terrain renderer. */
public final class ViewScreen extends Screen {
  private static KeyMapping shortcut;
  private final Screen parent;

  descent.HorizonOptions horizons = descent.HorizonOptions.current();
  private OceanMask.Visibility water = VerticalRender.visibility();
  Range range = VerticalRender.current();
  private int left, top;
  private static final int GOLD = 0xffffc47a, TEAL = 0xff87ead6;

  public static void register(IEventBus bus, ModContainer container) {
    container.registerExtensionPoint(
        IConfigScreenFactory.class, (mod, parent) -> new ViewScreen(parent));
    PitRenderer.register();
    Horizons.register();
    OceanRenderer.register();
    WorldTypeMenu.register();
    bus.addListener(ViewScreen::keys);
    NeoForge.EVENT_BUS.addListener(ViewScreen::tickKeys);
    NeoForge.EVENT_BUS.addListener(ViewScreen::terrainFog);
  }

  private static void keys(RegisterKeyMappingsEvent event) {
    shortcut = new KeyMapping("key.descent.view", -1, "key.categories.misc");
    event.register(shortcut);
  }

  private static void terrainFog(
      net.neoforged.neoforge.client.event.ViewportEvent.RenderFog event) {
    if (!descent.ShaftSight.active
        || event.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN
        || event.getType() != net.minecraft.world.level.material.FogType.NONE) return;
    var camera = event.getCamera();
    if (camera.getEntity() instanceof net.minecraft.world.entity.LivingEntity viewer
        && (viewer.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
            || viewer.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS))) return;
    float amount = descent.ShaftSight.blend(camera.getXRot());
    if (amount <= 0) return;
    event.setNearPlaneDistance(
        descent.ShaftSight.extend(event.getNearPlaneDistance(), amount, 2400));
    event.setFarPlaneDistance(
        descent.ShaftSight.extend(event.getFarPlaneDistance(), amount, descent.ShaftSight.FAR));
    event.setCanceled(true);
  }

  private static void tickKeys(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    while (shortcut != null && shortcut.consumeClick()) {
      if (mc.screen == null && mc.player != null) mc.setScreen(new ViewScreen(null));
    }
  }

  private static Component text(String key, Object... args) {
    return Component.translatable("descent.view." + key, args);
  }

  private ViewScreen(Screen parent) {
    super(text("title"));
    this.parent = parent;
  }

  protected void init() {
    left = (width - 284) / 2;
    top = (height - 188) / 2;
    addRenderableWidget(
            new Steps(
                left + 12,
                top + 29,
                260,
                14,
                (water.depth() - 48) / 8,
                n -> text("visibility", 48 + n * 8),
                n -> water = new OceanMask.Visibility(48 + n * 8, water.darkness())))
        .setTooltip(Tooltip.create(text("visibilityTip")));
    addRenderableWidget(
            new Steps(
                left + 12,
                top + 53,
                260,
                25,
                (water.darkness() - 25) / 5,
                n -> text("darkness", 25 + n * 5),
                n -> water = new OceanMask.Visibility(water.depth(), 25 + n * 5)))
        .setTooltip(Tooltip.create(text("darknessTip")));
    String value = range.sections()==0 ? "Renderer default" :
        range.fullDepth() && VerticalRender.shaftAvailable() ? "Full depth" : range.sections()+" sections";
    addRenderableWidget(Button.builder(Component.literal("Vertical distance   " + value + "…"),
        b -> minecraft.setScreen(new VerticalScreen(this))).bounds(left+12,top+79,260,20).build());
    addRenderableWidget(
        Button.builder(
                Component.literal("Distant Horizons…"),
                b -> minecraft.setScreen(new HorizonScreen(this, horizons)))
            .bounds(left + 12, top + 104, 260, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  water = OceanMask.Visibility.DEFAULT;
                  range = VerticalRender.DEFAULTS;
                  horizons = descent.HorizonOptions.DEFAULT;
                  rebuildWidgets();
                })
            .bounds(left + 12, top + 156, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 101, top + 156, 82, 20)
            .build());
    addRenderableWidget(
                Button.builder(
                        CommonComponents.GUI_DONE,
                        b -> {
                          boolean rebuild = !range.equals(VerticalRender.current());
                          VerticalRender.save(range,water);
                          if (rebuild && VerticalRender.applies(minecraft.level))
                            minecraft.levelRenderer.allChanged();
                          horizons.save();
                          onClose();
                        })
                    .bounds(left + 190, top + 156, 82, 20)
                    .build())
            .active =
        VerticalRender.loaded();
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
    super.renderBackground(g, mx, my, delta);
    g.fill(left, top, left + 284, top + 188, 0xff14212b);
    g.renderOutline(left, top, 284, 188, 0xffb17a46);
    g.drawCenteredString(font, title, left + 142, top + 10, GOLD);
    g.drawCenteredString(font, Horizons.status(), left + 142, top + 135, TEAL);
  }
  static final class Slider extends AbstractSliderButton {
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
