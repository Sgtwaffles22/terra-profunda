package descent.client;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Leave the pause menu grid and other mods' shortcuts in place. */
final class PauseShortcut {
  record Slot(int x, int y, int width) {}

  static Slot findSlot(int width, int height, List<? extends GuiEventListener> listeners) {
    for (int w : new int[] {112, 28}) {
      if (width < w + 12) continue;
      int[] columns = {width - w - 6, 6};
      for (int y = height - 26; y >= 6; y -= 24) {
        for (int x : columns) {
          // Reserve the center for Minecraft's pause title and menu.
          if (y < 42 && x < width / 2 + 62 && x + w > width / 2 - 62) continue;
          boolean clear = true;
          for (var listener : listeners) {
            if (listener instanceof AbstractWidget a && a.visible
                && x < a.getX() + a.getWidth() + 3 && x + w + 3 > a.getX()
                && y < a.getY() + a.getHeight() + 3 && y + 23 > a.getY()) {
              clear = false;
              break;
            }
          }
          if (clear) return new Slot(x, y, w);
        }
      }
    }
    return null;
  }

  static void add(ScreenEvent.Init.Post event) {
    if (!(event.getScreen() instanceof PauseScreen menu) || !menu.showsPauseMenu()) return;
    Slot slot = findSlot(menu.width, menu.height, event.getListenersList());
    if (slot == null) return;
    Component name = Component.translatable("descent.view.title");
    event.addListener(Button.builder(slot.width == 28 ? Component.literal("TP") : name,
            b -> Minecraft.getInstance().setScreen(new ViewScreen(menu)))
        .bounds(slot.x, slot.y, slot.width, 20)
        .tooltip(Tooltip.create(Component.translatable("key.descent.view")))
        .build());
  }

  private PauseShortcut() {}
}
