package descent.client;

import descent.OceanMask;
import descent.VerticalRender;
import descent.VerticalRender.Range;
import java.util.function.IntConsumer;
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
  private final boolean sodium;
  private Range draft;
  private OceanMask.Visibility water = VerticalRender.visibility();
  private Slider shaft;
  private Button detail;
  private int left, top;
  private static final int GOLD = 0xffffc47a, TEAL = 0xff87ead6;

  public static void register(IEventBus bus, ModContainer container) {
    container.registerExtensionPoint(
        IConfigScreenFactory.class, (mod, parent) -> new ViewScreen(parent));
    PitRenderer.register();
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
    sodium = VerticalRender.shaftAvailable();
    draft = VerticalRender.current();
  }

  @Override
  protected void init() {
    left = (width - 284) / 2;
    top = (height - 234) / 2;
    addRenderableWidget(
        new Slider(
            left + 12,
            top + 31,
            false,
            draft.sections(),
            n -> {
              draft = new Range(n, draft.shaft(), draft.adaptive());
              detail.visible = sodium && draft.fullDepth();
              shaft.active = sodium && n > 0;
            }));
    shaft =
        addRenderableWidget(
            new Slider(
                left + 12,
                top + 58,
                true,
                draft.shaft(),
                n -> {
                  draft = new Range(draft.sections(), n, draft.adaptive());
                  detail.visible = sodium && draft.fullDepth();
                }));
    shaft.active = sodium && draft.sections() > 0;
    detail =
        addRenderableWidget(
            Button.builder(
                    detailLabel(),
                    b -> {
                      draft = new Range(draft.sections(), draft.shaft(), !draft.adaptive());
                      b.setMessage(detailLabel());
                    })
                .bounds(left + 12, top + 152, 260, 20)
                .build());
    addRenderableWidget(
            new Steps(
                left + 12,
                top + 177,
                128,
                14,
                (water.depth() - 48) / 8,
                n -> text("visibility", 48 + n * 8),
                n -> water = new OceanMask.Visibility(48 + n * 8, water.darkness())))
        .setTooltip(Tooltip.create(text("visibilityTip")));
    addRenderableWidget(
            new Steps(
                left + 144,
                top + 177,
                128,
                25,
                (water.darkness() - 25) / 5,
                n -> text("darkness", 25 + n * 5),
                n -> water = new OceanMask.Visibility(water.depth(), 25 + n * 5)))
        .setTooltip(Tooltip.create(text("darknessTip")));
    detail.setTooltip(Tooltip.create(text("detailTip")));
    detail.visible = sodium && draft.fullDepth();
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  draft = VerticalRender.DEFAULTS;
                  water = OceanMask.Visibility.DEFAULT;
                  rebuildWidgets();
                })
            .bounds(left + 12, top + 202, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 101, top + 202, 82, 20)
            .build());
    addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, b -> apply())
                    .bounds(left + 190, top + 202, 82, 20)
                    .build())
            .active =
        VerticalRender.loaded();
  }

  private Component detailLabel() {
    return text(draft.adaptive() ? "adaptive" : "native");
  }

  private void apply() {
    boolean rangeChanged = !draft.equals(VerticalRender.current());
    if (VerticalRender.save(draft, water)
        && rangeChanged
        && VerticalRender.applies(minecraft.level)) minecraft.levelRenderer.allChanged();
    onClose();
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  @Override
  public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
    super.renderBackground(g, mx, my, delta);
    int x = left, y = top;
    g.fill(x, y, x + 284, y + 234, 0xffb17a46);
    g.fill(x + 2, y + 2, x + 282, y + 232, 0xff14212b);
    g.drawCenteredString(font, title, x + 142, y + 12, GOLD);
    int horizontal = minecraft.options.getEffectiveRenderDistance();
    int up = draft.above(horizontal), down = draft.below(horizontal, sodium);
    boolean full = sodium && draft.fullDepth();
    if (full) down = horizontal;
    boolean capped =
        !full
            && draft.sections() > 0
            && draft.sections() + (sodium ? draft.shaft() : 0) > horizontal;
    g.fill(x + 12, y + 87, x + 272, y + 149, 0xff0b161e);
    // Section ruler centred on the camera. Brass shows the deeper shaft range.
    int mid = y + 117;
    for (int i = -12; i <= 12; i++) {
      int extent = (int) Math.round(12.0 * (i < 0 ? up : down) / Math.max(1, horizontal));
      int color =
          i == 0
              ? 0xffffffff
              : Math.abs(i) > extent
                  ? 0xff283b47
                  : i > Math.round(12.0 * up / Math.max(1, horizontal)) ? GOLD : TEAL;
      int yy = mid + i * 2;
      g.fill(x + 22, yy, x + (i % 3 == 0 ? 42 : 36), yy + 1, color);
    }
    g.drawString(font, text("above", up * 16), x + 53, y + 94, TEAL);
    g.drawString(
        font,
        full ? text("floor") : text("below", down * 16),
        x + 53,
        y + 112,
        full || down > up ? GOLD : TEAL);
    g.drawString(font, text("limit", horizontal), x + 53, y + 131, 0xffadc2d1);
    if (full) return;
    Component note =
        !VerticalRender.loaded()
            ? text("unloaded")
            : draft.sections() == 0
                ? text("normal")
                : capped ? text("capped") : sodium ? text("near") : text("sodium");
    g.drawCenteredString(font, note, x + 142, y + 158, capped ? GOLD : 0xffbbcfdd);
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
