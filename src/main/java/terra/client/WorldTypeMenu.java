package terra.client;

import com.mojang.blaze3d.systems.RenderSystem;
import terra.Strata;
import terra.TerrainOptions;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.WorldTypeEntry;
import net.minecraft.network.chat.*;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** A modal dropdown anchored to the existing World Type control. */
final class WorldTypeMenu extends TerraScreen {
  private final Screen parent;
  private final AbstractWidget anchor;
  private final WorldTypeEntry current;
  private final Consumer<WorldTypeEntry> select;
  private final Runnable back;
  private final WorldChoices<WorldTypeEntry> choices;
  private final List<Button> rows = new ArrayList<>();
  private WorldChoices.Layout box;
  private int first = -1, panelBottom;
  private Checkbox large, integrated;
  private StringWidget seaStatus, netherStatus, range;
  private Button previous, next, done, cancel, advanced;
  private TerrainOptions options = TerrainOptions.DEFAULT;
  private int size;
  private Long seed;
  private boolean syncing;
  private final Map<WorldChoices.Family, TerrainScreen.Draft> drafts =
      new EnumMap<>(WorldChoices.Family.class);

  WorldChoices.Family family() {
    return choices.family(choices.selected());
  }

  private void choose(int index) {
    if (index == choices.selected()) return;
    if (family() != null)
      drafts.put(family(), new TerrainScreen.Draft(options, size, choices.integrated()));
    choices.choose(index);
    if (family() != null) {
      accept(
          drafts.getOrDefault(
              family(), new TerrainScreen.Draft(TerrainScreen.defaults(family()), 0, true)));
      // Checkbox has no setter. Suppress callbacks when restoring a Massive ocean draft.
      syncing = true;
      try {
        if (large.selected() != choices.large()) large.onPress();
        if (integrated.selected() != choices.integrated()) integrated.onPress();
      } finally {
        syncing = false;
      }
      updateStatus();
    }
    refresh();
  }

  long previewSeed() {
    return seed != null
        ? seed
        : parent instanceof CreateWorldScreen c ? c.getUiState().getSettings().options().seed() : 0;
  }

  net.minecraft.core.RegistryAccess registries() {
    return parent instanceof CreateWorldScreen c
        ? c.getUiState().getSettings().worldgenLoadContext()
        : null;
  }

  void seed(Long value) {
    seed = value;
  }

  void accept(TerrainScreen.Draft draft) {
    options = draft.options();
    size = draft.size();
    choices.large(size > 0);
    choices.integrated(draft.integrated());
  }

  static void register() {
    NeoForge.EVENT_BUS.addListener(WorldTypeMenu::click);
    NeoForge.EVENT_BUS.addListener(WorldTypeMenu::key);
    NeoForge.EVENT_BUS.addListener(WorldTypeMenu::wheel);
    NeoForge.EVENT_BUS.addListener(WorldTypeMenu::arrow);
  }

  private static Component text(String key) {
    return Component.translatable("terra.view.world." + key);
  }

  // Identify the real control by its typed value, independent of language,
  // widget ordering and the presence of other mods' controls.
  private static CycleButton<?> picker(Screen screen) {
    if (screen instanceof CreateWorldScreen) {
      for (var child : screen.children())
        if (child instanceof CycleButton<?> b
            && b.visible
            && b.active
            && b.getValue() instanceof WorldTypeEntry) return b;
    }
    return null;
  }

  private static void arrow(ScreenEvent.Render.Post event) {
    var b = picker(event.getScreen());
    if (b == null) return;
    int x = b.getX() + b.getWidth() + 5, y = b.getY() + b.getHeight() / 2 - 1;
    var g = event.getGuiGraphics();
    for (int i = 0; i < 4; i++) g.fill(x - 3 + i, y + i, x + 4 - i, y + i + 1, 0xffffffff);
  }

  private static boolean open(Screen screen, CycleButton<?> b) {
    var parent = (CreateWorldScreen) screen;
    var ui = parent.getUiState();
    var entries =
        CycleButton.DEFAULT_ALT_LIST_SELECTOR.getAsBoolean()
            ? ui.getAltPresetList()
            : ui.getNormalPresetList();
    if (entries.isEmpty()) return false;
    var mc = Minecraft.getInstance();
    b.playDownSound(mc.getSoundManager());
    mc.setScreen(
        new WorldTypeMenu(
            parent,
            b,
            entries,
            ui.getWorldType(),
            ui::setWorldType,
            () -> {
              mc.setScreen(parent);
              parent.setFocused(b);
            }));
    return true;
  }

  private static void click(ScreenEvent.MouseButtonPressed.Pre event) {
    if (event.getButton() != 0) return;
    var b = picker(event.getScreen());
    if (b == null) return;
    double x = event.getMouseX(), y = event.getMouseY();
    if ((b.isMouseOver(x, y)
            || x >= b.getX() + b.getWidth()
                && x < b.getX() + b.getWidth() + 10
                && y >= b.getY()
                && y < b.getY() + b.getHeight())
        && open(event.getScreen(), b)) event.setCanceled(true);
  }

  private static void key(ScreenEvent.KeyPressed.Pre event) {
    switch (event.getKeyCode()) {
      case 32, 257, 335, 264 -> {
        var b = picker(event.getScreen());
        if (b != null && b.isFocused() && open(event.getScreen(), b)) event.setCanceled(true);
      }
    }
  }

  private static void wheel(ScreenEvent.MouseScrolled.Pre event) {
    var b = picker(event.getScreen());
    if (b != null && b.isMouseOver(event.getMouseX(), event.getMouseY())) event.setCanceled(true);
  }

  WorldTypeMenu(
      Screen parent,
      AbstractWidget anchor,
      List<WorldTypeEntry> entries,
      WorldTypeEntry current,
      Consumer<WorldTypeEntry> select,
      Runnable back) {
    super(Component.translatable("selectWorld.mapType"));
    this.parent = parent;
    this.anchor = anchor;
    this.current = current;
    this.select = select;
    this.back = back;
    choices =
        new WorldChoices<>(
            entries,
            current,
            entry ->
                entry.preset() == null
                    ? ""
                    : entry.preset().unwrapKey().map(k -> k.location().toString()).orElse(""));
    size = choices.large() ? 1 : 0;
    options = TerrainScreen.defaults(family());
    if (parent instanceof CreateWorldScreen create
        && choices.configurable(choices.selected())
        && create.getUiState().getSettings().selectedDimensions().overworld().getBiomeSource()
            instanceof Strata s
        && s.hadal) {
      options = s.options;
      size = s.size();
    }
  }

  @Override
  protected void init() {
    if (parent.width != width || parent.height != height) parent.resize(minecraft, width, height);
    box =
        WorldChoices.Layout.at(
            width, height, anchor.getX(), anchor.getY() + anchor.getHeight(), choices.size());
    first =
        Math.clamp(
            first < 0 ? choices.selected() - box.visible() / 2 : first,
            0,
            choices.size() - box.visible());
    rows.clear();
    addRenderableWidget(
        new StringWidget(box.x() + 8, box.y() + 6, box.width() - 94, 12, title, font)
            .alignLeft()
            .setColor(0xffdc87));
    range =
        addRenderableWidget(
            new StringWidget(
                    box.x() + box.width() - 84, box.y() + 6, 76, 12, Component.empty(), font)
                .alignRight()
                .setColor(0xc2c8ce));
    for (int i = 0; i < box.visible(); i++) {
      final int slot = i;
      rows.add(
          addRenderableWidget(
              Button.builder(
                      Component.empty(),
                      button -> {
                        choose(first + slot);
                      })
                  .size(box.width() - 12, 20)
                  .build()));
    }
    int half = (box.width() - 16) / 2;
    large =
        addRenderableWidget(
            Checkbox.builder(text("large"), font)
                .maxWidth(half - 8)
                .selected(choices.large())
                .tooltip(Tooltip.create(text("large.info")))
                .onValueChange(
                    (b, value) -> {
                      if (syncing) return;
                      choices.large(value);
                      size = value ? 1 : 0;
                      updateStatus();
                    })
                .build());
    integrated =
        addRenderableWidget(
            Checkbox.builder(text("nether"), font)
                .maxWidth(half - 8)
                .selected(choices.integrated())
                .tooltip(Tooltip.create(text("nether.info")))
                .onValueChange(
                    (b, value) -> {
                      if (syncing) return;
                      choices.integrated(value);
                      updateStatus();
                    })
                .build());
    seaStatus =
        addRenderableWidget(
            new StringWidget(half - 8, 10, Component.empty(), font).alignLeft().setColor(0x96dfdb));
    netherStatus =
        addRenderableWidget(
            new StringWidget(half - 8, 10, Component.empty(), font).alignLeft().setColor(0x96dfdb));
    advanced =
        addRenderableWidget(
            Button.builder(
                    TerrainScreen.text("title"),
                    b ->
                        minecraft.setScreen(
                            new TerrainScreen(
                                this,
                                new TerrainScreen.Draft(options, size, choices.integrated()))))
                .size(box.width() - 26, 20)
                .build());
    updateStatus();
    boolean scroll = box.visible() < choices.size();
    previous =
        addRenderableWidget(
            Button.builder(Component.literal("▲"), b -> scroll(-box.visible()))
                .size(20, 20)
                .tooltip(Tooltip.create(text("previous")))
                .build());
    next =
        addRenderableWidget(
            Button.builder(Component.literal("▼"), b -> scroll(box.visible()))
                .size(20, 20)
                .tooltip(Tooltip.create(text("next")))
                .build());
    previous.visible = next.visible = scroll;
    int actionWidth = half - (scroll ? 24 : 0);
    done =
        addRenderableWidget(
            Button.builder(CommonComponents.GUI_DONE, b -> apply()).size(actionWidth, 20).build());
    cancel =
        addRenderableWidget(
            Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .size(actionWidth, 20)
                .build());
    refresh();
  }

  private void updateStatus() {
    seaStatus.setMessage(
        size == 2 ? TerrainScreen.text("size2") : text(choices.large() ? "wide" : "regular"));
    netherStatus.setMessage(
        choices.integrated()
            ? TerrainScreen.text("start", Integer.toString(options.top()))
            : text("separate"));
  }

  @Override
  boolean selected(AbstractButton b) {
    int i = rows.indexOf(b);
    return i >= 0 && i + first == choices.selected();
  }

  @Override
  Mark icon(AbstractButton b) {
    int i = rows.indexOf(b);
    if (i < 0) return b == advanced ? Mark.ATLAS : Mark.NONE;
    var family = choices.family(i + first);
    return family == null
        ? Mark.NONE
        : family == WorldChoices.Family.ASCENSION ? Mark.PEAK : Mark.CAVE;
  }

  private void refresh() {
    int x = box.x() + 6, y = box.y() + 20;
    range.setMessage(
        Component.literal(
            rows.isEmpty()
                ? ""
                : (first + 1) + "–" + (first + rows.size()) + " / " + choices.size()));
    advanced.visible =
        seaStatus.visible = netherStatus.visible = large.visible = integrated.visible = false;
    for (int i = 0; i < rows.size(); i++) {
      var row = rows.get(i);
      int index = first + i;
      boolean selected = index == choices.selected();
      var entry = choices.entry(index);
      var family = choices.family(index);
      String key = family == WorldChoices.Family.ASCENSION ? "ascension" : "terra";
      var name = family == null ? entry.describePreset() : text(key);
      if (family == WorldChoices.Family.ASCENSION) {
        var t =
            selected
                ? options
                : drafts.containsKey(family)
                    ? drafts.get(family).options()
                    : TerrainScreen.defaults(family);
        name =
            Component.translatable(
                "terra.view.world.ascension",
                Integer.toString(t.mountains().orElse(terra.MountainOptions.DEFAULT).peak()));
      }
      row.setTooltip(family == null ? null : Tooltip.create(text(key + ".info")));
      row.setMessage(selected ? Component.literal("✔  ").append(name).withColor(0xffdc87) : name);
      row.setPosition(x, y);
      y += WorldChoices.ROW;
      if (selected && choices.configurable(index)) {
        advanced.visible =
            seaStatus.visible = netherStatus.visible = large.visible = integrated.visible = true;
        large.setPosition(x + 8, y + 1);
        integrated.setPosition(box.x() + box.width() / 2 + 2, y + 1);
        seaStatus.setPosition(large.getX(), y + 20);
        netherStatus.setPosition(integrated.getX(), y + 20);
        advanced.setPosition(x + 7, y + 33);
        y += 57;
      }
    }
    y += 2;
    previous.setPosition(x, y);
    next.setPosition(box.x() + box.width() - 26, y);
    previous.active = first > 0;
    next.active = first + rows.size() < choices.size();
    done.setPosition(box.x() + box.width() / 2 - 2 - done.getWidth(), y);
    cancel.setPosition(box.x() + box.width() / 2 + 2, y);
    done.active = choices.result() != null;
    panelBottom = y + 24;
  }

  private void scroll(int amount) {
    first = Math.clamp(first + amount, 0, choices.size() - rows.size());
    refresh();
    if (getFocused() instanceof AbstractWidget w && (!w.active || !w.visible))
      setFocused(rows.get(0));
  }

  @Override
  protected void setInitialFocus() {
    if (rows.isEmpty()) {
      setInitialFocus(cancel);
      return;
    }
    setInitialFocus(rows.get(Math.clamp(choices.selected() - first, 0, rows.size() - 1)));
  }

  @Override
  public boolean keyPressed(int key, int scan, int mods) {
    int slot = rows.indexOf(getFocused());
    if (slot >= 0 && (key == 268 || key == 269)) {
      scroll(key == 268 ? -choices.size() : choices.size());
      setFocused(key == 268 ? rows.getFirst() : rows.getLast());
      return true;
    }
    if (slot >= 0 && (key == 264 || key == 265)) {
      int target = Math.clamp(first + slot + (key == 264 ? 1 : -1), 0, choices.size() - 1);
      if (target < first) scroll(-1);
      if (target >= first + rows.size()) scroll(1);
      setFocused(rows.get(target - first));
      return true;
    }
    if (key == 266 || key == 267) {
      scroll(key == 266 ? -rows.size() : rows.size());
      return true;
    }
    return super.keyPressed(key, scan, mods);
  }

  @Override
  public boolean mouseScrolled(double x, double y, double dx, double dy) {
    if (dy != 0) scroll(dy > 0 ? -1 : 1);
    return true;
  }

  @Override
  public boolean mouseClicked(double x, double y, int button) {
    if (x < box.x() || x >= box.x() + box.width() || y < box.y() || y >= panelBottom) {
      onClose();
      return true;
    }
    return super.mouseClicked(x, y, button);
  }

  private void apply() {
    var value = choices.result();
    // Avoid resetting edited flat-world settings when confirming the same entry.
    if (value != null && !value.equals(current)) select.accept(value);
    if (choices.configurable(choices.selected()) && parent instanceof CreateWorldScreen create) {
      var ui = create.getUiState();
      if (seed != null) ui.setSeed(Long.toString(seed));
      // Start from the preset again when returning from Massive to Large.
      if (ui.getSettings().selectedDimensions().overworld().getBiomeSource() instanceof Strata s
          && s.hadal) {
        if (s.size() == 2 && size == 1) ui.setWorldType(value);
        ui.updateDimensions(
            (access, dims) -> options.apply(access, dims, size, choices.integrated()));
      }
    }
    onClose();
  }

  @Override
  public void onClose() {
    back.run();
  }

  @Override
  public void renderBackground(GuiGraphics g, int x, int y, float tick) {
    // Keep the live settings screen, without hover or tooltip input. Finish
    // its text batches and discard only their depth, preserving the colors.
    parent.render(g, -10000, -10000, tick);
    g.flush();
    RenderSystem.depthMask(true);
    RenderSystem.clear(com.mojang.blaze3d.platform.GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    g.fill(0, 0, width, height, 0x8007101a);
    panel(g, box.x(), box.y(), box.width(), panelBottom - box.y());
    if (advanced.visible) {
      int left = box.x() + 5, right = box.x() + box.width() - 5, top = large.getY() - 4;
      int bottom = advanced.getBottom() + 3;
      int accent = family() == WorldChoices.Family.ASCENSION ? 0xff92dbec : 0xff9bddaa;
      g.fill(left, top, right, bottom, 0xff22303a);
      g.fill(left, top - 20, left + 2, bottom, accent);
      g.fill(left + 2, bottom - 1, right, bottom, accent);
    }
    g.flush();
  }
}
