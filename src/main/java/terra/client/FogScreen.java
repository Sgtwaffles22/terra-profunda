package terra.client;

import terra.FogOptions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Edit a draft. Only Done on the main settings screen writes the client config. */
final class FogScreen extends TerraScreen {
  private final ViewScreen parent;
  private final int[] end = new int[2], start = new int[2];
  private int left, top;

  private static Component text(String key, Object... args) {
    return Component.translatable("terra.view.fog." + key, args);
  }

  FogScreen(ViewScreen parent) {
    super(text("title"));
    this.parent = parent;
    load(parent.fog);
  }

  private void load(FogOptions options) {
    end[0] = options.caves();
    end[1] = options.nether();
    start[0] = options.caveStart();
    start[1] = options.netherStart();
  }

  FogOptions draft() {
    return new FogOptions(end[0], start[0], end[1], start[1]);
  }

  private void row(int index, int y) {
    var percent =
        new Steps(
            left + 12,
            y + 23,
            260,
            95,
            start[index],
            n -> end[index] == 0 ? text("auto") : text("start", n),
            n -> start[index] = n);
    percent.active = end[index] > 0;
    percent.setTooltip(Tooltip.create(text("startTip")));
    addRenderableWidget(
            new Steps(
                left + 12,
                y,
                260,
                FogOptions.MAX / 4,
                (end[index] + 3) / 4,
                n -> n == 0 ? text("vanilla") : text("end", n * 4),
                n -> {
                  end[index] = n * 4;
                  percent.active = n != 0;
                  percent.updateMessage();
                }))
        .setTooltip(Tooltip.create(text("distanceTip")));
    addRenderableWidget(percent);
  }

  @Override
  protected void init() {
    left = (width - 284) / 2;
    top = (height - Math.min(182, height)) / 2;
    row(0, top + 36);
    row(1, top + 96);
    addRenderableWidget(
        Button.builder(
                Component.translatable("terra.view.reset"),
                b -> {
                  load(FogOptions.DEFAULT);
                  rebuildWidgets();
                })
            .bounds(left + 12, top + Math.min(height, 182) - 29, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 101, top + Math.min(height, 182) - 29, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                CommonComponents.GUI_DONE,
                b -> {
                  parent.fog = draft();
                  onClose();
                })
            .bounds(left + 190, top + Math.min(height, 182) - 29, 82, 20)
            .build());
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  @Override
  public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
    super.renderBackground(g, mx, my, dt);
    page(g, left, top, 284, Math.min(height, 182), top + 8);
    mark(g, Mark.CAVE, left + 13, top + 22, FOAM);
    g.drawString(font, text("caves"), left + 30, top + 23, FOAM);
    mark(g, Mark.FIRE, left + 13, top + 82, 0xffff9459);
    g.drawString(font, text("nether"), left + 30, top + 83, 0xffffb579);
  }
}
