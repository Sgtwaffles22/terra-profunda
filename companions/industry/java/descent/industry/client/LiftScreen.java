package descent.industry.client;

import descent.industry.*;
import descent.industry.LiftNetwork.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LiftScreen extends Screen {
  private static final ResourceLocation FRAME =
      ResourceLocation.parse("descent:textures/gui/dispatch.png");
  private final Directory directory;
  private int page, selected = -1;
  private static final int ROWS = 4;
  private final Button[] floors = new Button[ROWS];
  private final Button[] commands = new Button[Action.values().length];
  private Button prev, next;

  private LiftScreen(Directory d) {
    super(Component.translatable("descent.lift.title"));
    directory = d;
    for (int i = 0; i < d.stops().size(); i++)
      if (d.stops().get(i).y() == d.current()) page = i / ROWS;
  }

  public static void open(Directory d) {
    Minecraft.getInstance().setScreen(new LiftScreen(d));
  }

  @Override
  public boolean isPauseScreen() {
    return false;
  }

  private Button key(int x, int y, int w, String name, Button.OnPress press) {
    var b =
        new Button(
            (width - 248) / 2 + x,
            (height - 198) / 2 + y,
            w,
            18,
            Component.literal(name),
            press,
            text -> text.get()) {
          @Override
          protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY();
            boolean hot = active && isHoveredOrFocused();
            g.fill(x, y, x + getWidth(), y + 18, hot ? 0xff65e0cb : 0xff142127);
            g.fill(
                x + 1,
                y + 1,
                x + getWidth() - 1,
                y + 17,
                hot ? 0xff265755 : active ? 0xff263942 : 0xff18232b);
            g.drawCenteredString(
                font, getMessage(), x + getWidth() / 2, y + 5, active ? 0xfff6eece : 0xff819696);
          }
        };
    return addRenderableWidget(b);
  }

  @Override
  protected void init() {
    for (int i = 0; i < ROWS; i++) {
      int slot = i;
      floors[i] =
          key(
              13,
              41 + 20 * i,
              222,
              "",
              b -> {
                selected = page * ROWS + slot;
                refresh();
              });
    }
    prev =
        key(
            13,
            123,
            28,
            "◀",
            b -> {
              page--;
              refresh();
            });
    next =
        key(
            207,
            123,
            28,
            "▶",
            b -> {
              page++;
              refresh();
            });
    for (var mode : Action.values()) {
      int i = mode.ordinal();
      commands[i] =
          key(
              i < 7 ? 12 + 32 * i : 12 + 56 * (i - 7),
              i < 7 ? 145 : 166,
              i < 7 ? 31 : 54,
              "",
              b -> {
                PacketDistributor.sendToServer(
                    new Request(directory.panel(), directory.stops().get(selected).y(), mode));
                onClose();
              });
      String key = "descent.lift." + mode.name().toLowerCase(java.util.Locale.ROOT);
      commands[i].setMessage(
          Component.literal(
              new String[] {
                    "Ride",
                    "Pair",
                    "Load",
                    "Call",
                    "Crew",
                    "Fast",
                    "Cart",
                    "3x3",
                    "5x5",
                    "3x3 Load",
                    "5x5 Load"
                  }
                  [i]));
      commands[i].setTooltip(Tooltip.create(Component.translatable(key + ".hint")));
    }
    refresh();
  }

  private void refresh() {
    var list = directory.stops();
    for (int i = 0; i < ROWS; i++) {
      int index = page * ROWS + i;
      var button = floors[i];
      button.visible = index < list.size();
      if (!button.visible) continue;
      Floor stop = list.get(index);
      boolean here = stop.y() == directory.current();
      button.active = !here;
      String text =
          (index == selected ? "▶  " : "")
              + "Y "
              + stop.y()
              + "   "
              + font.plainSubstrByWidth(stop.name(), 112)
              + (here ? "  •" : "")
              + (stop.dock() ? "  ▣" : "");
      button.setMessage(
          Component.literal(text)
              .withColor(here ? 0xffbb65 : index == selected ? 0x71f0db : 0xe5e9dc));
    }
    prev.active = page > 0;
    next.active = (page + 1) * ROWS < list.size();
    for (var action : Action.values())
      commands[action.ordinal()].active =
          selected >= 0
              && selected / ROWS == page
              && (action != Action.FREIGHT
                  || list.get(selected).dock()
                      && list.stream().anyMatch(s -> s.y() == directory.current() && s.dock()));
  }

  @Override
  public void render(GuiGraphics g, int x, int y, float partial) {
    super.render(g, x, y, partial);
    int left = (width - 248) / 2, top = (height - 198) / 2;
    g.drawString(font, title, left + 15, top + 14, 0xffffd694);
    String rpm = directory.rpm() < 0 ? "" : Math.round(directory.rpm()) + " RPM  /  ";
    String floor = rpm + "Y " + directory.current();
    g.drawString(font, floor, left + 233 - font.width(floor), top + 14, 0xff88e8d4);
    g.drawCenteredString(
        font,
        (page + 1) + " / " + ((directory.stops().size() + ROWS - 1) / ROWS),
        left + 124,
        top + 128,
        0xff79c7bf);
    int pulse = (int) ((System.currentTimeMillis() / 38) % 209);
    g.fill(left + 14 + pulse, top + 31, left + 24 + pulse, top + 33, 0xff84fbe4);
  }

  @Override
  public void renderBackground(GuiGraphics g, int x, int y, float partial) {
    super.renderBackground(g, x, y, partial);
    g.blit(FRAME, (width - 248) / 2, (height - 198) / 2, 0, 0, 248, 198, 256, 256);
  }
}
