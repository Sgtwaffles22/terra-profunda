package terra.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;

/** Artwork and controls are scoped to our screens, including the world-type popup. */
abstract class TerraScreen extends Screen {
  private static final ResourceLocation LAND =
      ResourceLocation.fromNamespaceAndPath("terra", "textures/gui/strata.png");
  private static final ResourceLocation BANNER =
      ResourceLocation.fromNamespaceAndPath("terra", "textures/gui/banner.png");
  static final int BRASS = 0xffd5a960,
      SAND = 0xffffdd9b,
      FOAM = 0xff84e3d0,
      INK = 0xff070f17,
      IVORY = 0xfffff6de,
      MUTED = 0xff98acb4;

  TerraScreen(Component name) {
    super(name);
  }

  @Override
  public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
    g.blit(LAND, 0, 0, width, height, 0, 0, 640, 360, 640, 360);
    g.fillGradient(0, 0, width, height, 0x38131a2a, 0x3904101b);
  }

  static void banner(GuiGraphics g, int x, int y, int w, int h) {
    g.blit(BANNER, x, y, w, h, 0, 0, 2172, 724, 2172, 724);
  }

  static void gem(GuiGraphics g, int x, int y, int color) {
    g.fill(x - 1, y - 3, x + 2, y + 4, INK);
    g.fill(x - 3, y - 1, x + 4, y + 2, INK);
    g.fill(x - 1, y - 1, x + 2, y + 2, color);
    g.fill(x - 2, y, x + 3, y + 1, color);
    g.fill(x, y - 2, x + 1, y + 3, color);
    g.fill(x, y - 1, x + 1, y, IVORY);
    g.fill(x + 1, y, x + 2, y + 1, 0x46071827);
    g.fill(x, y + 1, x + 1, y + 2, 0x68071827);
  }

  static void panel(GuiGraphics g, int x, int y, int w, int h) {
    int b = y + h, r = x + w;
    g.fill(x + 3, y + 4, r + 2, b + 3, 0x80020911);
    g.fill(x, y + 4, r, b - 4, INK);
    g.fill(x + 4, y, r - 4, b, INK);
    g.fillGradient(x + 2, y + 2, r - 2, b - 2, 0xff435c67, 0xff12202a);
    g.fillGradient(x + 3, y + 3, r - 3, b - 3, 0xff192d39, 0xff0c1926);
    g.fill(x + 6, y + 1, r - 6, y + 2, 0xff77542f);
    g.fill(x + 6, y + 2, r - 6, y + 3, BRASS);
    g.fill(x + 6, b - 3, r - 6, b - 2, 0xffad8046);
    g.fill(x + 2, y + 5, x + 3, b - 5, 0xffa97c46);
    g.fill(r - 3, y + 5, r - 2, b - 5, 0xffa97c46);
    for (int i = 0; i < 4; i++) {
      int sx = (i & 1) == 0 ? 1 : -1, sy = i < 2 ? 1 : -1;
      int dx = sx == 1 ? x : r, dy = sy == 1 ? y : b;
      // Stepped brass corner plates inset into the slate frame.
      g.fill(dx, dy + sy * 2, dx + sx * 6, dy + sy * 7, INK);
      g.fill(dx + sx * 2, dy, dx + sx * 7, dy + sy * 6, INK);
      g.fill(dx + sx, dy + sy * 3, dx + sx * 6, dy + sy * 13, 0xff966337);
      g.fill(dx + sx * 3, dy + sy, dx + sx * 15, dy + sy * 5, 0xff966337);
      g.fill(dx + sx * 2, dy + sy * 3, dx + sx * 5, dy + sy * 11, BRASS);
      g.fill(dx + sx * 3, dy + sy * 2, dx + sx * 13, dy + sy * 4, SAND);
      gem(g, dx + (sx > 0 ? 4 : -5), dy + (sy > 0 ? 4 : -5), FOAM);
    }
  }

  void heading(GuiGraphics g, Component text, int center, int y, int span, int color) {
    int half = font.width(text) / 2;
    if (span > half + 14) {
      g.fill(center - span, y + 4, center - half - 8, y + 5, 0xff806844);
      g.fill(center + half + 8, y + 4, center + span, y + 5, 0xff806844);
      gem(g, center - half - 8, y + 4, color);
      gem(g, center + half + 8, y + 4, color);
    }
    g.drawCenteredString(font, text, center, y, color);
  }

  void page(GuiGraphics g, int x, int y, int w, int h, int titleY) {
    panel(g, x, y, w, h);
    heading(g, title, x + w / 2, titleY, w / 2 - 14, SAND);
  }

  // Keep the original button as the input and narration target. Cycle and check
  // widgets keep Minecraft's own selection, key bindings and callback order.
  @Override
  protected <T extends GuiEventListener & Renderable & NarratableEntry> T addRenderableWidget(
      T item) {
    if (!(item instanceof AbstractButton button)) return super.addRenderableWidget(item);
    var tips = new WidgetTooltipHolder();
    addRenderableOnly(
        (g, mx, my, dt) -> {
          if (!button.visible) return;
          boolean over = button.isMouseOver(mx, my);
          boolean focus = button.isFocused() && minecraft.getLastInputType().isKeyboard();
          drawControl(g, button, over || focus);
          if (tips.get() != button.getTooltip()) tips.set(button.getTooltip());
          tips.refreshTooltipForNextRenderPass(over, focus, button.getRectangle());
        });
    return addWidget(item);
  }

  enum Mark {
    NONE,
    PEAK,
    WIND,
    MIST,
    DEPTH,
    WATER,
    CAVE,
    FIRE,
    ATLAS,
    DONE,
    RESET,
    WAVES,
    SOUND
  }

  // Eleven-square glyphs, drawn at Minecraft's GUI resolution.
  private static final int[][] ART = {
    {},
    {0, 0x40, 0xe0, 0x150, 0x238, 0x514, 0x40a, 0x482, 0x5e2, 0x7ff},
    {0x30, 0x48, 0x8, 0x7f8, 0, 0x3ff, 0x2, 0x72, 0x1c},
    {0, 0x70, 0xf8, 0x1fc, 0, 0x7be, 0, 0x3ef, 0, 0x1dc},
    {0x20, 0x70, 0xa8, 0x20, 0x20, 0x20, 0x20, 0xa8, 0x70, 0x20},
    {0x20, 0x20, 0x70, 0xf8, 0x1fc, 0x1fc, 0x17c, 0xbc, 0x78},
    {0, 0x70, 0xf8, 0x1fc, 0x3be, 0x71f, 0x60f, 0x607, 0x703, 0x787},
    {0x20, 0x30, 0x38, 0xb8, 0xfc, 0x1dc, 0x1ac, 0x14c, 0x88, 0x70},
    {0x20, 0x1fc, 0x122, 0x292, 0x2f2, 0x2d2, 0x242, 0x122, 0xfc, 0x20},
    {0, 0, 0x1, 0x3, 0x206, 0x30c, 0x198, 0xf0, 0x60},
    {0, 0x1f0, 0x308, 0x704, 0x7c4, 0x4, 0x204, 0x108, 0xf0},
    {0, 0, 0x18c, 0x673, 0, 0x18c, 0x673, 0, 0x18c, 0x673},
    {0, 0x24, 0x62, 0xe9, 0x7e5, 0x7e5, 0x7e5, 0xe9, 0x62, 0x24}
  };

  static void mark(GuiGraphics g, Mark m, int x, int y, int tint) {
    int[] lines = ART[m.ordinal()];
    for (int j = 0; j < lines.length; j++) {
      for (int i = 0; i < 11; ) {
        if ((lines[j] & (1024 >> i)) == 0) {
          i++;
          continue;
        }
        int start = i;
        while (i < 11 && (lines[j] & (1024 >> i)) != 0) i++;
        int light = m == Mark.PEAK && j < 5 || m == Mark.CAVE && j < 3 ? IVORY : tint;
        g.fill(x + start, y + j, x + i, y + j + 1, light);
      }
    }
  }

  Mark icon(AbstractButton b) {
    return Mark.NONE;
  }

  boolean selected(AbstractButton b) {
    return false;
  }

  private void drawControl(GuiGraphics g, AbstractButton b, boolean hot) {
    int x = b.getX(), y = b.getY(), w = b.getWidth(), h = b.getHeight(), mid = y + h / 2;
    if (b instanceof Checkbox box) {
      int tint = !b.active ? MUTED : hot ? SAND : box.selected() ? FOAM : 0xff9aafbd;
      g.fill(x, mid - 7, x + 14, mid + 7, INK);
      g.renderOutline(x + 1, mid - 6, 12, 12, tint);
      if (box.selected()) mark(g, Mark.DONE, x + 2, mid - 5, tint);
      g.drawString(font, b.getMessage(), x + 18, mid - 4, !b.active ? MUTED : hot ? SAND : IVORY);
      return;
    }
    boolean done =
        b.getMessage().equals(CommonComponents.GUI_DONE)
            || b.getMessage().equals(Component.literal("Done"));
    boolean selected = selected(b), enabled = b.active || selected;
    int color = !enabled ? MUTED : hot ? 0xffffffff : selected ? SAND : IVORY;
    bevel(g, x, y, w, h, hot && enabled, done, selected, enabled);
    Mark glyph = icon(b);
    if (glyph == Mark.NONE && done) glyph = Mark.DONE;
    if (glyph == Mark.NONE && b.getMessage().equals(Component.translatable("terra.view.reset")))
      glyph = Mark.RESET;
    if (glyph != Mark.NONE && font.width(b.getMessage()) + 25 <= w) {
      int start = x + (w - font.width(b.getMessage()) - 17) / 2;
      mark(g, glyph, start, mid - 5, enabled ? (hot ? SAND : done ? IVORY : FOAM) : MUTED);
      g.drawString(font, b.getMessage(), start + 17, mid - 4, color);
    } else {
      if (b instanceof CycleButton<?> && font.width(b.getMessage()) + 24 <= w) {
        for (int i = 0; i < 3; i++) {
          g.fill(x + 6 + i, mid - i, x + 7 + i, mid + i + 1, FOAM);
          g.fill(x + w - 7 - i, mid - i, x + w - 6 - i, mid + i + 1, FOAM);
        }
      }
      b.renderString(g, font, color);
    }
  }

  static void bevel(
      GuiGraphics g,
      int x,
      int y,
      int w,
      int h,
      boolean hot,
      boolean done,
      boolean lit,
      boolean enabled) {
    g.fill(x, y + 2, x + w, y + h - 2, INK);
    g.fill(x + 2, y, x + w - 2, y + h, INK);
    int trim = !enabled ? 0xff30414a : hot ? SAND : lit ? BRASS : done ? 0xff65cbb4 : 0xff536875;
    g.renderOutline(x + 1, y + 1, w - 2, h - 2, trim);
    int top =
        !enabled
            ? 0xff192830
            : lit ? 0xff655035 : done ? 0xff256f66 : hot ? 0xff3a606c : 0xff304755;
    int low =
        !enabled
            ? 0xff14212c
            : lit ? 0xff3c3126 : done ? 0xff144944 : hot ? 0xff254556 : 0xff1a2d3b;
    g.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, top, low);
    g.fill(x + 2, y + 3, x + 3, y + h - 4, 0x20ffffff);
    g.fill(x + w - 3, y + 3, x + w - 2, y + h - 3, 0x4b061320);
    g.fill(x + 2, y + h - 4, x + w - 2, y + h - 2, 0x66000610);
    g.fill(x + 3, y + 2, x + w - 3, y + 3, hot ? 0x55fff0c0 : 0x2dffffff);
    g.fill(x + 3, y + 3, x + w - 3, y + h / 2, 0x08ffffff);
    for (int k = 0; k < 4; k++) {
      int dx = x + ((k & 1) == 0 ? 1 : w - 2), dy = y + (k < 2 ? 1 : h - 2);
      g.fill(dx, dy, dx + 1, dy + 1, INK);
    }
    if (lit) g.fill(x + 4, y + h - 3, x + w - 4, y + h - 2, BRASS);
  }

  abstract static class Rail extends AbstractSliderButton {
    Rail(int x, int y, int w, int h, Component label, double initial) {
      super(x, y, w, h, label, initial);
    }

    boolean sideLabel() {
      return false;
    }

    @Override
    public void renderWidget(GuiGraphics g, int mx, int my, float dt) {
      int x = getX(),
          y = getY(),
          w = getWidth(),
          h = getHeight(),
          base = sideLabel() ? y + h / 2 : y + h - 5;
      boolean hot = isHoveredOrFocused() && active;
      g.fillGradient(x, y, x + w, y + h, 0xff091725, 0xff102330);
      if (hot) g.renderOutline(x, y, w, h, BRASS);
      int thumb = x + 4 + (int) Math.round(value * (w - 8));
      g.fill(x + 4, base - 1, x + w - 4, base + 2, INK);
      g.fill(x + 4, base, x + w - 4, base + 1, 0xff475d6c);
      if (active) g.fill(x + 4, base, thumb, base + 1, hot ? SAND : FOAM);
      for (int step = 1; step < 4; step++) {
        int xTick = x + 4 + step * (w - 8) / 4;
        g.fill(xTick, base - 1, xTick + 1, base + 2, active && xTick < thumb ? FOAM : 0xff617987);
      }
      gem(g, thumb, base, active ? SAND : MUTED);
      g.pose().pushPose();
      g.pose().translate(0, sideLabel() ? 0 : -3, 0);
      renderScrollingString(
          g,
          net.minecraft.client.Minecraft.getInstance().font,
          4,
          !active ? MUTED : hot ? SAND : IVORY);
      g.pose().popPose();
    }
  }
}
