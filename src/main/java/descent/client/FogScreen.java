package descent.client;

import descent.FogOptions;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Edit a draft. Only Done on the main settings screen writes the client config. */
final class FogScreen extends Screen {
  private final ViewScreen parent;
  private final int[] end = new int[2], start = new int[2];
  private int left, top;

  private static Component text(String key, Object... args) {
    return Component.translatable("descent.view.fog." + key, args);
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
    var percent = new Steps(left + 12, y + 23, 260, 95, start[index],
        n -> end[index] == 0 ? text("auto") : text("start", n), n -> start[index] = n);
    percent.active = end[index] > 0;
    percent.setTooltip(Tooltip.create(text("startTip")));
    addRenderableWidget(new Steps(left + 12, y, 260, FogOptions.MAX / 4,
        (end[index] + 3) / 4,
        n -> n == 0 ? text("vanilla") : text("end", n * 4),
        n -> {
          end[index] = n * 4;
          percent.active = n != 0;
          percent.updateMessage();
        })).setTooltip(Tooltip.create(text("distanceTip")));
    addRenderableWidget(percent);
  }

  @Override
  protected void init() {
    left = (width - 284) / 2;
    top = (height - 196) / 2;
    row(0, top + 40);
    row(1, top + 108);
    addRenderableWidget(Button.builder(Component.translatable("descent.view.reset"), b -> {
      load(FogOptions.DEFAULT);
      rebuildWidgets();
    }).bounds(left + 12, top + 164, 82, 20).build());
    addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
        .bounds(left + 101, top + 164, 82, 20).build());
    addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> {
      parent.fog = draft();
      onClose();
    }).bounds(left + 190, top + 164, 82, 20).build());
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  @Override
  public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
    super.renderBackground(g, mx, my, dt);
    g.fill(left, top, left + 284, top + 196, 0xff14212b);
    g.renderOutline(left, top, 284, 196, 0xffb17a46);
    g.drawCenteredString(font, title, left + 142, top + 10, 0xffffc47a);
    g.drawCenteredString(font, text("caves"), left + 142, top + 27, 0xff87ead6);
    g.drawCenteredString(font, text("nether"), left + 142, top + 95, 0xff87ead6);
  }
}
