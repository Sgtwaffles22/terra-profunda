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
  private boolean oceanFloorLimit;
  private int profile, fps, percent, work, x, y;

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
    oceanFloorLimit = t.oceanFloorLimit();
    profile = t.profile();
    work = t.work();
    fps = t.target();
    percent = t.detail();
  }

  HorizonOptions result() {
    return new HorizonOptions(
        values[0], profile, values[1], values[2], values[3], values[4], values[5], fps, percent,
        work, oceanFloorLimit);
  }

  protected void init() {
    x = (width - 296) / 2;
    y = (height - 178) / 2;
    addRenderableWidget(
        CycleButton.<Integer>builder(i -> Component.literal(NAMES[i]))
            .withValues(0, 1, 2, 3)
            .withInitialValue(profile)
            .create(x, y + 16, 145, 20, Component.literal("View"), (b, n) -> profile = n));
    String[] modes = {"DH default", "4 at 75%", "5 at 85%", "6 at 90%", "6 at 100%"};
    addRenderableWidget(
            CycleButton.<Integer>builder(i -> Component.literal(modes[i]))
                .withValues(0, 1, 2, 3, 4)
                .withInitialValue(work)
                .create(x + 149, y + 16, 147, 20, Component.literal("CPU"), (b, n) -> work = n))
        .setTooltip(
            Tooltip.create(
                Component.literal(
                    "Local DH threads and runtime. DH default releases CPU, detail radius and"
                        + " travel priority. Two logical processors are reserved when possible.")));
    String[] labels = {
      "View overrides",
      "Cave culling",
      "Ocean culling",
      "Simplify textures",
      "Adaptive work",
      "Statistics"
    };
    String[] help = {
      "Apply view quality and culling options. CPU, detail radius and the ocean depth limit work"
          + " independently.",
      "Skip distant rendering in enclosed spaces.",
      "Skip distant rendering deep underwater and above continuous deep water when looking straight"
          + " down.",
      "Use flat colors for DH models on Balanced and Maximum FPS.",
      "Slow work under load. Balanced can use 90% runtime while stationary.",
      "Show FPS, server tick time, completed DH jobs per second, initial coverage and waits."
    };
    for (int i = 0; i < 6; i++) {
      int k = i;
      addRenderableWidget(
          Checkbox.builder(Component.literal(labels[i]), font)
              .pos(x + 2 + (i % 2) * 149, y + 38 + 20 * (i / 2))
              .maxWidth(145)
              .selected(values[i])
              .onValueChange((b, v) -> values[k] = v)
              .tooltip(Tooltip.create(Component.literal(help[k])))
              .build());
    }
    addRenderableWidget(
        Checkbox.builder(Component.literal("Hide distant ocean detail below Y 0"), font)
            .pos(x + 2, y + 98)
            .maxWidth(292)
            .selected(oceanFloorLimit)
            .onValueChange((b, v) -> oceanFloorLimit = v)
            .tooltip(
                Tooltip.create(
                    Component.literal(
                        "Only affects distant oceans seen from above. Diving restores full depth."
                            + " Land, rivers, lakes and cached terrain stay unchanged.")))
            .build());
    addRenderableWidget(
        new Steps(
            x,
            y + 117,
            145,
            42,
            (fps - 30) / 5,
            n -> Component.literal("Target " + (30 + n * 5) + " FPS"),
            n -> fps = 30 + n * 5));
    addRenderableWidget(
            new Steps(
                x + 149,
                y + 117,
                147,
                20,
                percent / 5,
                n -> Component.literal(n == 0 ? "Surface only" : "Detail radius " + n * 5 + "%"),
                n -> percent = n * 5))
        .setTooltip(
            Tooltip.create(
                Component.literal(
                    "Maximum detail after startup. 25% of 256 chunks is 64."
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
    g.drawCenteredString(font, Horizons.status(), x + 148, y + 141, 0x87ead6);
  }
}
