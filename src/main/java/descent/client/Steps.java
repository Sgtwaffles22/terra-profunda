package descent.client;

import java.util.function.*;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

/** Discrete steps for mouse, drag and left/right keys. */
final class Steps extends AbstractSliderButton {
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
