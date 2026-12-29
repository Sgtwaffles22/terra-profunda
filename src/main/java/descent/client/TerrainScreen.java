package descent.client;

import descent.TerrainOptions;
import java.util.function.IntConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;

/** The inner Done updates only the dropdown's draft. */
final class TerrainScreen extends Screen {
  record Draft(TerrainOptions options, int size, boolean integrated) {}

  private final WorldTypeMenu parent;
  private int size, depth, caves, frequency, thickness, openings;
  private boolean integrated, rivers, ores, biomes;
  private Steps layers;
  private int x, y;
  private descent.Geology geology;
  private Long seed;

  long previewSeed() {
    return seed != null ? seed : parent == null ? 0 : parent.previewSeed();
  }

  net.minecraft.core.RegistryAccess registries() {
    return parent == null ? null : parent.registries();
  }

  void applyRelief(Draft d, Long value) {
    load(d);
    if (value != null) seed = value;
  }

  static Component text(String key, Object... values) {
    return Component.translatable("descent.view.terrain." + key, values);
  }

  TerrainScreen(WorldTypeMenu parent, Draft draft) {
    super(text("title"));
    this.parent = parent;
    load(draft);
  }

  private void load(Draft d) {
    size = d.size;
    integrated = d.integrated;
    var t = d.options;
    geology = t.geology().enabled ? t.geology() : descent.Geology.DEFAULT;
    openings = t.openings();
    depth = t.depth();
    caves = t.caves();
    frequency = t.frequency();
    thickness = t.thickness();
    rivers = t.rivers();
    ores = t.ores();
    biomes = t.biomes();
  }

  Draft draft() {
    return new Draft(
        new TerrainOptions(
            depth, caves, frequency, rivers, thickness, ores, biomes, geology, openings),
        size,
        integrated);
  }

  private void choice(String name, int col, int row, int value, IntConsumer change) {
    var b =
        CycleButton.<Integer>builder(i -> text(name + i))
            .withValues(0, 1, 2)
            .withInitialValue(value)
            .create(
                x + col * 150, y + row * 23, 146, 20, text(name), (button, n) -> change.accept(n));
    b.setTooltip(Tooltip.create(text(name + "Tip")));
    addRenderableWidget(b);
  }

  private void check(String name, int col, int row, boolean value, Checkbox.OnValueChange change) {
    addRenderableWidget(
        Checkbox.builder(text(name), font)
            .pos(x + col * 150 + 3, y + row * 23 + 1)
            .maxWidth(143)
            .selected(value)
            .onValueChange(change)
            .tooltip(Tooltip.create(text(name + "Tip")))
            .build());
  }

  protected void init() {
    x = (width - 296) / 2;
    y = (height - 174) / 2 + 20;
    choice("size", 0, 0, size, n -> size = n);
    choice("depth", 1, 0, depth, n -> depth = n);
    choice("caves", 0, 1, caves, n -> caves = n);
    addRenderableWidget(
            new Steps(
                x + 150,
                y + 23,
                146,
                20,
                (frequency - 50) / 5,
                n -> text("frequency", 50 + 5 * n),
                n -> frequency = 50 + 5 * n))
        .setTooltip(Tooltip.create(text("frequencyTip")));
    check("rivers", 0, 2, rivers, (b, v) -> rivers = v);
    boolean faults = geology.get(descent.Geology.Field.FAULTS) > 0;
    var breaches =
        addRenderableWidget(
            CycleButton.<Integer>builder(i -> text("openings" + i))
                .withValues(0, 1, 2, 3)
                .withInitialValue(faults ? openings : 0)
                .create(x + 150, y + 46, 146, 20, text("openings"), (b, v) -> openings = v));
    breaches.active = faults;
    breaches.setTooltip(Tooltip.create(text(faults ? "openingsTip" : "faultsOff")));
    check(
        "nether",
        0,
        3,
        integrated,
        (b, v) -> {
          integrated = v;
          layers.active = v;
        });
    layers =
        addRenderableWidget(
            new Steps(
                x + 150,
                y + 69,
                146,
                4,
                (thickness - 256) / 64,
                n -> text("layers", 256 + n * 64),
                n -> thickness = 256 + n * 64));
    layers.active = integrated;
    layers.setTooltip(Tooltip.create(text("layersTip")));
    check("ores", 0, 4, ores, (b, v) -> ores = v);
    check("biomes", 1, 4, biomes, (b, v) -> biomes = v);
    addRenderableWidget(
        Button.builder(text("relief"), b -> minecraft.setScreen(new ReliefScreen(this)))
            .bounds(x, y + 114, 296, 17)
            .build());
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  load(new Draft(TerrainOptions.DEFAULT, 0, true));
                  rebuildWidgets();
                })
            .bounds(x, y + 132, 96, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(x + 100, y + 132, 96, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                CommonComponents.GUI_DONE,
                b -> {
                  if (seed != null) parent.seed(seed);
                  parent.accept(draft());
                  onClose();
                })
            .bounds(x + 200, y + 132, 96, 20)
            .build());
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
    super.renderBackground(g, mx, my, delta);
    g.fill(x - 6, y - 20, x + 302, y + 156, 0xff121a22);
    g.renderOutline(x - 6, y - 20, 308, 176, 0xffc3ae83);

    var options = draft().options;
    var nether = integrated ? text("start", Integer.toString(options.top())) : text("separate");
    var bed =
        depth == 0 ? text("vanilla") : text("floor", Integer.toString(options.floor(integrated)));
    g.drawCenteredString(font, bed, x + 73, y - 14, 0x96dfdb);
    g.drawCenteredString(font, nether, x + 223, y - 14, 0x96dfdb);
  }
}
