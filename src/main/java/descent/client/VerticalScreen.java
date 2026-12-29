package descent.client;
import descent.VerticalRender;
import descent.VerticalRender.Range;
import descent.client.ViewScreen.Slider;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;

final class VerticalScreen extends Screen {
  private final ViewScreen parent;
  private final boolean sodium;
  private Range draft;
  private Slider shaft;
  private Button detail;
  private int left,top;
  private static final int GOLD=0xffffc47a, TEAL=0xff87ead6;
  private static Component text(String key, Object... args) {
    return Component.translatable("descent.view." + key, args);
  }

  VerticalScreen(ViewScreen parent) {
    super(Component.literal("Vertical view distance"));
    this.parent = parent;
    sodium = VerticalRender.shaftAvailable();
    draft = parent.range;
  }

  @Override
  protected void init() {
    left = (width - 284) / 2;
    top = (height - 211) / 2;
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
    detail.setTooltip(Tooltip.create(text("detailTip")));
    detail.visible = sodium && draft.fullDepth();
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  draft = VerticalRender.DEFAULTS;

                  rebuildWidgets();
                })
            .bounds(left + 12, top + 178, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 101, top + 178, 82, 20)
            .build());
    addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, b -> apply())
                    .bounds(left + 190, top + 178, 82, 20)
                    .build())
            .active =
        VerticalRender.loaded();
  }

  private Component detailLabel() {
    return text(draft.adaptive() ? "adaptive" : "native");
  }

  private void apply() {
    parent.range = draft;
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
    g.fill(x, y, x + 284, y + 211, 0xffb17a46);
    g.fill(x + 2, y + 2, x + 282, y + 209, 0xff14212b);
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

}
