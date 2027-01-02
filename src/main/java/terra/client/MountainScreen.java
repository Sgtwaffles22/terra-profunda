package terra.client;

import static terra.client.TerrainScreen.text;

import terra.Landforms;
import terra.MountainOptions;
import terra.MountainStyle;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.CommonComponents;

/** Edits a local draft until the player confirms the mountain page. */
final class MountainScreen extends TerraScreen {
  private final TerrainScreen parent;
  private int x, y, peak, frequency, ruggedness, snow;
  private boolean caves, falls;
  private MountainStyle style;
  private int footer;

  MountainScreen(TerrainScreen parent, MountainOptions initial) {
    super(text("range"));
    this.parent = parent;
    load(initial);
  }

  private void load(MountainOptions m) {
    style = m.style();
    peak = m.peak();
    frequency = m.frequency();
    ruggedness = m.ruggedness();
    snow = m.snow();
    caves = m.caves();
    falls = m.waterfalls();
  }

  MountainOptions result() {
    return new MountainOptions(
        peak,
        frequency,
        ruggedness,
        snow,
        caves,
        falls,
        Landforms.OFF).withStyle(style);
  }

  private void slider(
      String name, int dx, int dy, int min, int max, int value, IntConsumer update) {
    addRenderableWidget(
            new Steps(
                x + dx,
                y + dy + 22,
                146,
                max - min,
                value - min,
                n -> text(name, Integer.toString(n + min)),
                n -> update.accept(n + min)))
        .setTooltip(Tooltip.create(text(name + "Tip")));
  }

  private void toggle(String key, int dx, boolean value, Checkbox.OnValueChange change) {
    addRenderableWidget(
        Checkbox.builder(text(key), font)
            .pos(x + dx, y + 84)
            .maxWidth(142)
            .selected(value)
            .onValueChange(change)
            .tooltip(Tooltip.create(text(key + "Tip")))
            .build());
  }

  @Override
  protected void init() {
    x = (width - 296) / 2;
    footer = height >= 158 ? 126 : 106;
    y = (height - footer - 20) / 2;
    addRenderableWidget(
        CycleButton.<MountainStyle>builder(v -> text("style." + v.getSerializedName()))
            .withValues(MountainStyle.values())
            .withInitialValue(style)
            .withTooltip(v -> Tooltip.create(text("style." + v.getSerializedName() + "Tip")))
            .create(x, y + 17, 296, 20, text("style"), (button, value) -> style = value));
    slider("peak", 0, 17, 256, 500, peak, n -> peak = n);
    slider("snow", 150, 17, 160, 500, snow, n -> snow = n);
    slider("ranges", 0, 39, 25, 175, frequency, n -> frequency = n);
    slider("rugged", 150, 39, 0, 200, ruggedness, n -> ruggedness = n);
    toggle("galleries", 4, caves, (b, v) -> caves = v);
    toggle("falls", 154, falls, (b, v) -> falls = v);
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  load(MountainOptions.DEFAULT);
                  rebuildWidgets();
                })
            .bounds(x, y + footer, 96, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(x + 100, y + footer, 96, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                CommonComponents.GUI_DONE,
                b -> {
                  parent.mountains(result());
                  onClose();
                })
            .bounds(x + 200, y + footer, 96, 20)
            .build());
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  @Override
  public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
    super.renderBackground(g, mx, my, delta);
    page(g, x - 8, y - 5, 312, footer + 29, y + 3);
    if (footer > 106) g.drawCenteredString(
        font, text("space", Integer.toString(767 - peak)), x + 148, y + 110, 0x96dfdb);
  }
}
