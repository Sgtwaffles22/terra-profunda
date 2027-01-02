package terra.client;

import static terra.Geology.Field.*;

import terra.*;
import terra.Geology.Field;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.*;
import net.minecraft.world.level.levelgen.WorldOptions;

final class ReliefScreen extends TerraScreen {
  static final String[] TABS = {"Oceans", "Caves", "Geology", "Water", "Nether"};
  static final Field[][] FIELDS = {
    {TRENCHES, SHELF},
    {HEIGHT, LINKS, VERTICAL},
    {REGIONS, FAULTS, BANDS, ORES},
    {AQUIFERS, SEAS, RIVERS},
    {LAVA_SEAS, VAULTS, VOLCANISM}
  };
  static final String[] LABELS = {
    "Trenches",
    "Shelf width",
    "Cavern height",
    "Connections",
    "Verticality",
    "Rock regions",
    "Faults",
    "Band folding",
    "Ore yield",
    "Aquifers",
    "Inland seas",
    "River density",
    "Lava seas",
    "Vault size",
    "Deep volcanism",
    "Landform frequency",
    "Intensity"
  };
  static final String[] PRESETS = {
    "Balanced", "Realistic", "Extreme", "Ocean World", "Hollow Earth", "Volcanic", "Custom"
  };
  private final TerrainScreen parent;
  private TerrainScreen.Draft draft;
  private Geology geo;
  private int page, x, y, mode, preset;

  void page(int tab) {
    page = tab;
  }

  private Long seed;
  private TerrainPreview preview;
  private long refresh;
  private CycleButton<Integer> picker;
  private Button modeButton;

  private static Component txt(String v) {
    return Component.literal(v);
  }

  ReliefScreen(TerrainScreen parent) {
    super(txt("Terrain and preview"));
    this.parent = parent;
    draft = parent.draft();
    geo = draft.options().geology();
    preset = draft.equals(preset(0)) ? 0 : 6;
  }

  static TerrainScreen.Draft preset(int n) {
    Geology g = Geology.DEFAULT;
    g =
        switch (n) {
          case 1 -> g.with(FAULTS, 45).with(BANDS, 65).with(VOLCANISM, 35);
          case 2 -> g.with(TRENCHES, 175).with(FAULTS, 165).with(HEIGHT, 160);
          case 3 -> g.with(SHELF, 65).with(TRENCHES, 150);
          case 4 -> g.with(HEIGHT, 195).with(LINKS, 195).with(VERTICAL, 170).with(SEAS, 175);
          case 5 -> g.with(VOLCANISM, 200).with(LAVA_SEAS, 170).with(FAULTS, 175).with(VAULTS, 165);
          default -> g;
        };
    return new TerrainScreen.Draft(
        new TerrainOptions(
            n == 1 ? 1 : 2,
            n == 4 ? 2 : n == 2 ? 1 : 0,
            n == 4 ? 145 : n == 1 ? 75 : 100,
            true,
            n == 5 ? 512 : 256,
            true,
            true,
            g),
        n == 3 ? 2 : 0,
        true);
  }

  TerrainScreen.Draft result() {
    var t = draft.options();
    return new TerrainScreen.Draft(
        new TerrainOptions(
                t.depth(),
                t.caves(),
                t.frequency(),
                t.rivers(),
                t.thickness(),
                t.ores(),
                t.biomes(),
                geo,
                t.openings())
            .withMountains(t.mountains().orElse(null)),
        draft.size(),
        draft.integrated());
  }

  @Override
  boolean selected(AbstractButton b) {
    return !b.active;
  }

  @Override
  Mark icon(AbstractButton b) {
    for (int i = 0; i < TABS.length; i++)
      if (b.getMessage().equals(txt(TABS[i])))
        return switch (i) {
          case 0 -> Mark.WAVES;
          case 3 -> Mark.WATER;
          case 1 -> Mark.CAVE;
          case 2 -> Mark.PEAK;
          default -> Mark.FIRE;
        };
    return b == modeButton ? Mark.ATLAS : Mark.NONE;
  }

  private Button button(String name, int dx, int dy, int w, Runnable r) {
    return addRenderableWidget(
        Button.builder(txt(name), b -> r.run()).bounds(x + dx, y + dy, w, 18).build());
  }

  private void changed() {
    preview = null;
    refresh = System.nanoTime() + 140000000L;
  }

  protected void init() {
    x = (width - 308) / 2;
    y = (height - 176) / 2 + (height >= 212 ? 10 : 0);
    for (int i = 0; i < TABS.length; i++) {
      int tab = i;
      button(
                  TABS[i],
                  (i % 3) * 103,
                  (i / 3) * 20,
                  101,
                  () -> {
                    page(tab);
                    rebuildWidgets();
                  })
              .active =
          i != page;
    }
    modeButton =
        button(
            new String[] {"Map", "Depth", "Section"}[mode],
            206,
            20,
            101,
            () -> {
              mode = (mode + 1) % 3;
              changed();
              rebuildWidgets();
            });
    modeButton.setTooltip(
        Tooltip.create(txt("Switch between terrain, depth and a west–east section at Z 0.")));
    picker =
        addRenderableWidget(
            CycleButton.<Integer>builder(i -> txt(PRESETS[i]))
                .withValues(0, 1, 2, 3, 4, 5, 6)
                .withInitialValue(preset)
                .create(
                    x,
                    y + 42,
                    164,
                    20,
                    txt("Preset"),
                    (b, v) -> {
                      preset = v;
                      if (v < 6) {
                        var presetDraft = preset(v);
                        draft =
                            new TerrainScreen.Draft(
                                presetDraft
                                    .options()
                                    .withMountains(draft.options().mountains().orElse(null)),
                                presetDraft.size(),
                                presetDraft.integrated());
                        geo = draft.options().geology();
                        changed();
                        rebuildWidgets();
                      }
                    }));
    picker.setTooltip(
        Tooltip.create(txt("Presets keep your mountain settings. Custom keeps all changes.")));
    int row = 0;
    for (Field f : FIELDS[page]) {
      var slider =
          addRenderableWidget(
              new Steps(
                  x,
                  y + 64 + 22 * row++,
                  164,
                  40,
                  geo.get(f) / 5,
                  n -> txt(LABELS[f.ordinal()] + " " + n * 5 + "%"),
                  n -> {
                    geo = geo.with(f, n * 5);
                    preset = 6;
                    picker.setValue(6);
                    changed();
                  }));
      slider.active =
          switch (f) {
            case TRENCHES, SHELF -> draft.options().depth() > 0;
            case RIVERS -> draft.options().rivers();
            case LAVA_SEAS, VAULTS -> draft.integrated();
            default -> true;
          };
      slider.setTooltip(
          Tooltip.create(
              txt(
                  switch (f) {
                    case FAULTS ->
                        "Zero disables deep faults and their surface openings. Adjust openings on"
                            + " the previous screen.";
                    case VOLCANISM -> "Underground magma chambers and submerged vents only.";
                    case ORES ->
                        "100% repeats vanilla ore rates every 128 blocks. Compatible imports"
                            + " use their own ore settings.";
                    case RIVERS ->
                        "River frequency. Enable underground rivers in the previous screen.";
                    case LAVA_SEAS -> "Adjust the size of open basins around the Nether lava sea.";
                    case REGIONS -> "Regional rock contrast. Zero keeps the biome palette.";
                    default -> "100% is the balanced setting. Changes apply to the new world.";
                  })));
    }
    button(
        "New seed",
        0,
        156,
        102,
        () -> {
          seed = WorldOptions.randomSeed();
          changed();
        });
    button("Cancel", 105, 156, 98, this::onClose);
    button(
        "Done",
        206,
        156,
        100,
        () -> {
          parent.applyRelief(result(), seed);
          onClose();
        });
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  public void renderBackground(GuiGraphics gr, int mx, int my, float partial) {
    super.renderBackground(gr, mx, my, partial);
    if (height >= 212) page(gr, x - 6, y - 24, 320, 205, y - 16);
    else panel(gr, x - 6, y - 2, 320, 180);
    gr.renderOutline(x + 168, y + 41, 139, 94, BRASS);
    if (preview == null && System.nanoTime() >= refresh)
      preview =
          new TerrainPreview(
              parent.registries(),
              parent.family(),
              result(),
              seed == null ? parent.previewSeed() : seed,
              mode);
    gr.fill(x + 169, y + 42, x + 306, y + 134, 0xff0a1016);
    if (preview != null) preview.draw(gr, x + 171, y + 44);
    gr.drawCenteredString(
        font,
        preview != null && !preview.available() ? "Preview unavailable" : "Estimate · ±2048",
        x + 237,
        y + 135,
        0xffd895);
    gr.drawCenteredString(
        font, "" + (seed == null ? parent.previewSeed() : seed), x + 237, y + 146, 0xa7e5e6);
    if (preview != null
        && preview.available()
        && mx >= x + 171
        && mx < x + 303
        && my >= y + 44
        && my < y + 132) {
      int wx = ((mx - x - 171) / 2 - 33) * 62, wz = mode == 2 ? 0 : ((my - y - 44) / 2 - 22) * 94;
      int wy = preview.sliceY((my - y - 44) / 2);
      setTooltipForNextRenderPass(txt("X " + wx + "  Z " + wz + (mode == 2 ? "  Y " + wy : "")));
    }
  }
}
