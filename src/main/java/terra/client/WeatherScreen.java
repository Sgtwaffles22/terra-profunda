package terra.client;

import terra.Atmosphere;
import terra.VerticalRender.Wind;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class WeatherScreen extends TerraScreen {
  private final ViewScreen parent;
  private static final String[] KEYS = {"wind", "shelter", "ambience", "snow", "whiteout"};
  private final int[] levels = new int[5];
  private int heightY, left, top;

  WeatherScreen(ViewScreen parent) {
    super(text("title"));
    this.parent = parent;
    load(parent.wind, parent.weather);
  }

  static Component text(String key, Object... args) {
    return Component.translatable("terra.weather." + key, args);
  }

  private void load(Wind wind, Atmosphere weather) {
    heightY = wind.startY();
    levels[0] = wind.volume();
    levels[1] = weather.shelter();
    levels[2] = weather.ambience();
    levels[3] = weather.snow();
    levels[4] = weather.whiteout();
  }

  Atmosphere draft() {
    return new Atmosphere(levels[1], levels[2], levels[3], levels[4]);
  }

  @Override
  protected void init() {
    left = (width - 284) / 2;
    top = (height - Math.min(height, 224)) / 2;
    int step = height >= 224 ? 24 : 21;
    int first = height >= 224 ? 29 : 21;
    addRenderableWidget(
            new Steps(
                    left + 146,
                    top + first,
                    126,
                    Wind.MAX - Wind.MIN,
                    heightY - Wind.MIN,
                    n -> Component.translatable("terra.view.windHeight", Wind.MIN + n),
                    n -> heightY = Wind.MIN + n)
                .labelOnLeft(134))
        .setTooltip(Tooltip.create(Component.translatable("terra.view.windHeightTip")));
    for (int i = 0; i < KEYS.length; i++) {
      int index = i;
      var key = KEYS[i];
      addRenderableWidget(
              new Steps(
                      left + 146,
                      top + first + (i + 1) * step,
                      126,
                      100,
                      levels[i],
                      n ->
                          text(
                              key,
                              n == 0 ? CommonComponents.OPTION_OFF : Component.literal(n + "%")),
                      n -> levels[index] = n)
                  .labelOnLeft(134))
          .setTooltip(Tooltip.create(text(key + "Tip")));
    }
    addRenderableWidget(
        Button.builder(
                Component.translatable("terra.view.reset"),
                b -> {
                  load(Wind.DEFAULT, Atmosphere.DEFAULT);
                  rebuildWidgets();
                })
            .bounds(left + 12, top + Math.min(height, 224) - 29, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 101, top + Math.min(height, 224) - 29, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                CommonComponents.GUI_DONE,
                b -> {
                  parent.wind = new Wind(heightY, levels[0]);
                  parent.weather = draft();
                  onClose();
                })
            .bounds(left + 190, top + Math.min(height, 224) - 29, 82, 20)
            .build());
  }

  @Override
  public void onClose() {
    minecraft.setScreen(parent);
  }

  @Override
  public void renderBackground(GuiGraphics g, int x, int y, float dt) {
    super.renderBackground(g, x, y, dt);
    page(g, left, top, 284, Math.min(height, 224), top + 9);
    if (height >= 224) g.drawCenteredString(font, text("help"), left + 142, top + 175, 0xff87ead6);
  }
}
