package terra.client;

import java.util.function.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Discrete steps for mouse, drag and left/right keys. */
final class Steps extends TerraScreen.Rail {
  private final int maximum;
  private final IntFunction<Component> label;
  private final IntConsumer change;

  Steps(
      int x,
      int y,
      int width,
      int steps,
      int initial,
      IntFunction<Component> label,
      IntConsumer change) {
    super(x, y, width, 20, Component.empty(), initial / (double) steps);
    this.maximum = steps;
    this.label = label;
    this.change = change;
    updateMessage();
  }

  private int labelSpace;

  @Override
  boolean sideLabel() {
    return labelSpace > 0;
  }

  Steps labelOnLeft(int space) {
    labelSpace = space;
    return this;
  }

  @Override
  protected void renderScrollingString(GuiGraphics g, Font font, int margin, int color) {
    if (labelSpace == 0) {
      super.renderScrollingString(g, font, margin, color);
      return;
    }
    int x = getX() - labelSpace;
    if (font.width(getMessage()) <= labelSpace - 5)
      g.drawString(font, getMessage(), x, getY() + (getHeight() - font.lineHeight) / 2, color);
    else
      renderScrollingString(
          g, font, getMessage(), x, getY(), getX() - 5, getY() + getHeight(), color);
  }

  private int step() {
    return (int) Math.round(value * maximum);
  }

  protected void updateMessage() {
    setMessage(label.apply(step()));
  }

  protected void applyValue() {
    int n = step();
    value = n / (double) maximum;
    change.accept(n);
  }

  public boolean keyPressed(int key, int scan, int mods) {
    if (active && (key == 262 || key == 263)) {
      value = Math.clamp(step() + (key == 262 ? 1 : -1), 0, maximum) / (double) maximum;
      applyValue();
      updateMessage();
      return true;
    }
    return super.keyPressed(key, scan, mods);
  }
}
