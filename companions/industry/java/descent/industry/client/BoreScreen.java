package descent.industry.client;

import descent.industry.*;
import descent.industry.BoreMenu.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class BoreScreen extends Screen {
  private View view;
  private int ticks;
  private int left, top;

  private BoreScreen(View v) {
    super(Component.literal("Tunnel controls"));
    view = v;
  }

  public static void open(View v) {
    var mc = Minecraft.getInstance();
    if (v.initial()) mc.setScreen(new BoreScreen(v));
    else if (mc.screen instanceof BoreScreen screen && screen.view.at().equals(v.at())) {
      boolean rebuild =
          v.profile() != screen.view.profile() || v.running() != screen.view.running();
      screen.view = v;
      if (rebuild) screen.rebuildWidgets();
    }
  }

  @Override
  public void tick() {
    if (minecraft.player == null || !minecraft.player.canInteractWithBlock(view.at(), 0)) {
      onClose();
      return;
    }
    if (++ticks % 20 == 0) PacketDistributor.sendToServer(new Select(view.at(), 6));
  }

  public boolean isPauseScreen() {
    return false;
  }

  private Button button(int x, int y, int width, String label, int action) {
    return addRenderableWidget(
        Button.builder(
                Component.literal(label),
                b -> PacketDistributor.sendToServer(new Select(view.at(), action)))
            .bounds(left + x, top + y, width, 20)
            .build());
  }

  protected void init() {
    left = (width - 270) / 2;
    top = (height - 202) / 2;
    for (int i = 0; i < 3; i++)
      button(10 + i * 84, 92, 82, new String[] {"7 × 7", "9 × 9", "11 × 9"}[i], i).active =
          !view.running() && view.profile() != i;
    button(10, 167, 84, view.running() ? "Stop" : "Start", view.running() ? 4 : 3);
    button(98, 167, 78, "Collect", 5);
    addRenderableWidget(
        Button.builder(Component.literal("Done"), b -> onClose())
            .bounds(left + 180, top + 167, 80, 20)
            .build());
  }

  public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
    super.renderBackground(g, mx, my, partial);
    int x = left, y = top;
    g.fill(x, y, x + 270, y + 202, 0xffad7543);
    g.fill(x + 2, y + 2, x + 268, y + 200, 0xff14212b);
    g.drawString(font, "RAIL WORKS   /   TUNNEL PROFILE", x + 12, y + 10, 0xffffce80);
    for (int i = 0; i < 3; i++) {
      int cx = x + 51 + i * 84, r = 3 + i, h = i == 0 ? 7 : 9;
      boolean selected = i == view.profile();
      g.fill(cx - 41, y + 27, cx + 41, y + 90, selected ? 0xff337672 : 0xff223544);
      for (int v = -r; v <= r; v++)
        for (int k = 0; k < h; k++) {
          int color =
              Math.abs(v) == r || k == 0 || k == h - 1
                  ? 0xffa78256
                  : k == 1 && (r == 5 ? Math.abs(v) == 2 : v == 0) ? 0xffffc362 : 0xff101924;
          int px = cx + v * 5 - 2, py = y + 68 - k * 5;
          g.fill(px, py, px + 4, py + 4, color);
        }
      g.drawCenteredString(
          font, i == 2 ? "Double" : "Single", cx, y + 77, selected ? 0xff98fff1 : 0xffb9d3e0);
    }
    g.drawString(font, font.plainSubstrByWidth(view.report(), 246), x + 12, y + 120, 0xffffc387);
    g.drawString(font, view.supplies(), x + 12, y + 134, 0xffaeede4);
    int offset = (int) (System.currentTimeMillis() / 75 % 20);
    for (int i = 0; i < 12; i++)
      g.fill(
          x + 12 + i * 20 + (view.running() ? offset : 0),
          y + 151,
          x + 20 + i * 20 + (view.running() ? offset : 0),
          y + 154,
          view.running() ? 0xff69ffdc : 0xff52636d);
  }
}
