package descent.client;

import descent.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class HorizonScreen extends Screen {
  private static final String[] NAMES = {"Maximum FPS", "Balanced", "Quality", "Cinematic"};
  private final ViewScreen parent;
  private final boolean[] values = new boolean[6];
  private int profile, fps, percent, x, y;

  HorizonScreen(ViewScreen parent, HorizonOptions t) {
    super(Component.literal("Distant Horizons"));
    this.parent = parent;
    load(t);
  }

  private void load(HorizonOptions t) {
    values[0] = t.enabled();
    values[1] = t.caves();
    values[2] = t.ocean();
    values[3] = t.textures();
    values[4] = t.throttle();
    values[5] = t.overlay();
    profile = t.profile();
    fps = t.target();
    percent = t.detail();
  }

  HorizonOptions result() {
    return new HorizonOptions(
        values[0], profile, values[1], values[2], values[3], values[4], values[5], fps, percent);
  }

  protected void init() {
    x = (width - 296) / 2;
    y = (height - 178) / 2;
    addRenderableWidget(
        CycleButton.<Integer>builder(i -> Component.literal(NAMES[i]))
            .withValues(0, 1, 2, 3)
            .withInitialValue(profile)
            .create(
                x,
                y + 16,
                296,
                20,
                Component.literal("Profile"),
                (b, n) -> {
                  profile = n;
                  percent = new int[] {0, 25, 50, 100}[n];
                  rebuildWidgets();
                }));
    String[] labels = {
      "Enable integration",
      "Cave culling",
      "Ocean culling",
      "Simplify textures",
      "Adaptive work",
      "Statistics"
    };
    String[] help = {
      "Only active in The Long Descent worlds with compatible DH.",
      "Skip distant rendering in enclosed spaces.",
      "Skip distant rendering deep underwater and above continuous deep water when looking straight"
          + " down.",
      "Use flat colors for DH models on Balanced and Maximum FPS.",
      "Slow background work during frame drops, fast travel or slow server ticks.",
      "Show FPS, server tick time and the current DH policy."
    };
    for (int i = 0; i < 6; i++) {
      int k = i;
      addRenderableWidget(
          Checkbox.builder(Component.literal(labels[i]), font)
              .pos(x + 2 + (i % 2) * 149, y + 40 + 22 * (i / 2))
              .maxWidth(145)
              .selected(values[i])
              .onValueChange((b, v) -> values[k] = v)
              .tooltip(Tooltip.create(Component.literal(help[k])))
              .build());
    }
    addRenderableWidget(
        new Steps(
            x,
            y + 106,
            145,
            42,
            (fps - 30) / 5,
            n -> Component.literal("Target " + (30 + n * 5) + " FPS"),
            n -> fps = 30 + n * 5));
    addRenderableWidget(
            new Steps(
                x + 149,
                y + 106,
                147,
                20,
                percent / 5,
                n -> Component.literal(n == 0 ? "Surface only" : "Detail radius " + n * 5 + "%"),
                n -> percent = n * 5))
        .setTooltip(
            Tooltip.create(
                Component.literal(
                    "Single-player second pass as a share of DH distance. 25% of 256 chunks is 64."
                        + " Zero requests surface only.")));
    addRenderableWidget(
        Button.builder(
                Component.literal("Defaults"),
                b -> {
                  load(HorizonOptions.DEFAULT);
                  rebuildWidgets();
                })
            .bounds(x, y + 154, 96, 20)
            .build());
    addRenderableWidget(
        Button.builder(Component.literal("Cancel"), b -> onClose())
            .bounds(x + 100, y + 154, 96, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                Component.literal("Done"),
                b -> {
                  parent.horizons = result();
                  onClose();
                })
            .bounds(x + 200, y + 154, 96, 20)
            .build());
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
    super.renderBackground(g, mx, my, dt);
    g.fill(x - 4, y - 2, x + 300, y + 178, 0xff14212b);
    g.drawCenteredString(font, title, x + 148, y + 3, 0xffcf89);
    g.drawCenteredString(font, Horizons.status(), x + 148, y + 135, 0x87ead6);
  }
}
