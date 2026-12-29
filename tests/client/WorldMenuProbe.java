package descent.client;

import java.util.*;
import java.util.concurrent.atomic.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.WorldTypeEntry;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.*;
import net.minecraft.resources.*;
import net.minecraft.util.FormattedCharSequence;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Exercise Minecraft buttons without launching a graphics context. */
public final class WorldMenuProbe {
  static void require(boolean ok) {
    if (!ok) throw new AssertionError();
  }

  static WorldTypeEntry entry(String id) {
    var key = ResourceKey.create(Registries.WORLD_PRESET, ResourceLocation.parse(id));
    return new WorldTypeEntry(Holder.Reference.createStandAlone(new HolderOwner<>() {}, key));
  }

  static final List<String> presets =
      List.of(
          "minecraft:normal",
          "descent:hadal",
          "descent:hadal_vanilla",
          "descent:large_oceans",
          "descent:large_oceans_vanilla",
          "descent:beyond",
          "descent:long_descent",
          "other:hadal",
          "minecraft:flat");

  static void model() {
    for (int i = 0; i < presets.size(); i++) {
      String id = presets.get(i);
      var options = new WorldChoices<>(presets, id, v -> v);
      require(options.size() == 5);
      for (int row = 0; row < options.size(); row++)
        require(!options.entry(row).equals("descent:beyond"));
      if (i == 5) require(options.selected() == -1 && options.result() == null);
      else require(options.result().equals(id));
      require(options.hadal(options.selected()) == (i >= 1 && i <= 4));
      options.choose(1);
      for (boolean large : new boolean[] {true, false})
        for (boolean integrated : new boolean[] {true, false}) {
          options.large(large);
          options.integrated(integrated);
          require(options.result().equals(presets.get((large ? 3 : 1) + (integrated ? 0 : 1))));
          options.choose(3);
          require(options.result().equals("other:hadal"));
          options.choose(1);
          require(options.large() == large && options.integrated() == integrated);
        }
    }
    var filtered = new ArrayList<>(presets);
    filtered.remove(3);
    var limited = new WorldChoices<>(filtered, "minecraft:debug_all_block_states", v -> v);
    filtered.remove("descent:beyond");
    require(limited.result() == null && limited.size() == filtered.size());
    for (int i = 0; i < filtered.size(); i++) {
      limited.choose(i);
      require(!limited.hadal(i) && limited.result().equals(filtered.get(i)));
    }
    var crowded =
        new WorldChoices<>(
            List.of(
                "minecraft:normal",
                "minecraft:flat",
                "other:oceans",
                "descent:beyond",
                "other:beyond",
                "descent:long_descent",
                "descent:large_oceans_vanilla",
                "descent:large_oceans",
                "descent:hadal_vanilla",
                "descent:hadal"),
            "other:beyond",
            v -> v);
    require(crowded.hadal(1) && crowded.entry(2).equals("descent:long_descent"));
    require(crowded.entry(3).equals("minecraft:flat") && crowded.result().equals("other:beyond"));
    require(new WorldChoices<>(List.of("descent:beyond"), "descent:beyond", v -> v).size() == 0);
    for (int h : new int[] {180, 230, 240, 300, 450, 1080})
      for (int count : new int[] {0, 1, 6, 12, 83}) {
        var b = WorldChoices.Layout.at(320, h, 132, 96, count);
        require(b.x() >= 0 && b.x() + b.width() <= 320 && b.y() >= 0 && b.y() + b.height() <= h);
        require(b.visible() >= Math.min(1, count) && b.visible() <= count);
      }
  }

  // Keep the parent color buffer, but finish its text before resetting depth.
  static void backdrop() throws Exception {
    ClassNode type = new ClassNode();
    try (var stream = WorldMenuProbe.class.getResourceAsStream("WorldTypeMenu.class")) {
      new ClassReader(stream).accept(type, ClassReader.SKIP_DEBUG);
    }
    var order = new ArrayList<String>();
    for (var method : type.methods) {
      if (!method.name.equals("renderBackground")) continue;
      for (var insn : method.instructions) {
        if (!(insn instanceof MethodInsnNode call)) continue;
        require(!call.name.equals("renderWithTooltip"));
        if (call.name.equals("clear")) {
          var flags = call.getPrevious().getPrevious();
          require(flags instanceof IntInsnNode n && n.operand == 256);
        }
        if (!call.owner.endsWith("WorldChoices$Layout")) order.add(call.name);
      }
    }
    require(
        order.equals(
            List.of(
                "render",
                "flush",
                "depthMask",
                "clear",
                "fill",
                "fill",
                "fill",
                "renderOutline",
                "flush")));
  }

  static void layout(Screen menu) {
    var widgets =
        menu.children().stream()
            .filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast)
            .filter(w -> w.visible)
            .toList();
    for (int i = 0; i < widgets.size(); i++) {
      var a = widgets.get(i);
      require(
          a.getX() >= 0
              && a.getY() >= 0
              && a.getRight() <= menu.width
              && a.getBottom() <= menu.height);
      for (var b : widgets.subList(0, i))
        require(
            a.getRight() <= b.getX()
                || b.getRight() <= a.getX()
                || a.getBottom() <= b.getY()
                || b.getBottom() <= a.getY());
    }
  }

  public static void main(String[] args) throws Exception {
    backdrop();
    model();
    try {
      Class.forName("com.ibm.icu.text.ArabicShapingException");
    } catch (ClassNotFoundException absent) {
      System.out.println(
          "WORLD MENU preset and layout checks passed. Widget test skipped because the client ICU4J"
              + " library is absent.");
      return;
    }
    var parent = new Screen(Component.empty()) {};
    parent.width = 320;
    parent.height = 240;
    var anchor = Button.builder(Component.empty(), b -> {}).bounds(5, 55, 150, 20).build();
    var entries = new ArrayList<>(presets.stream().map(WorldMenuProbe::entry).toList());
    for (int i = 0; i < 17; i++) entries.add(entry("other:type_" + i));
    var font =
        new Font(id -> null, false) {
          public int width(FormattedText s) {
            return 88;
          }

          public int width(FormattedCharSequence s) {
            return 88;
          }

          public List<FormattedCharSequence> split(FormattedText s, int w) {
            return List.of(FormattedCharSequence.EMPTY);
          }
        };
    var field = Screen.class.getDeclaredField("font");
    field.setAccessible(true);
    var initial = new TerrainScreen.Draft(descent.TerrainOptions.DEFAULT, 0, true);
    var advanced = new TerrainScreen(null, initial);
    field.set(advanced, font);
    advanced.width = 320;
    advanced.height = 180;
    advanced.init();
    layout(advanced);
    for (int tab = 0; tab < ReliefScreen.TABS.length; tab++) {
      var relief = new ReliefScreen(advanced);
      relief.page(tab);
      field.set(relief, font);
      relief.width = 320;
      relief.height = 180;
      relief.init();
      layout(relief);
      require(relief.result().equals(initial));
      var option =
          relief.children().stream()
              .filter(Steps.class::isInstance)
              .map(Steps.class::cast)
              .findFirst()
              .orElseThrow();
      option.keyPressed(262, 0, 0);
      require(!relief.result().equals(initial));
    }
    require(ReliefScreen.TABS.length == 5);
    var old =
        com.google.gson.JsonParser.parseString(
            "{\"volcanic_islands\":true,\"geology\":{\"mountains\":200,\"detail\":150,\"ruggedness\":65,\"valleys\":160,\"islands\":100,\"faults\":45}}");
    var migrated =
        descent.TerrainOptions.CODEC
            .parse(com.mojang.serialization.JsonOps.INSTANCE, old)
            .getOrThrow();
    require(migrated.geology().get(descent.Geology.Field.FAULTS) == 45);
    require(
        descent.TerrainOptions.CODEC
            .encodeStart(com.mojang.serialization.JsonOps.INSTANCE, migrated)
            .getOrThrow()
            .toString()
            .equals("{\"geology\":{\"faults\":45}}"));
    require(migrated.openings() == 0 && initial.options().openings() == 2);
    var codec = descent.TerrainOptions.CODEC;
    var ops = com.mojang.serialization.JsonOps.INSTANCE;
    var opening =
        advanced.children().stream()
            .filter(CycleButton.class::isInstance)
            .map(CycleButton.class::cast)
            .toList()
            .getLast();
    for (int mode : new int[] {3, 0, 1, 2}) {
      opening.mouseScrolled(0, 0, 0, -1);
      var selected = advanced.draft();
      require(opening.active && selected.options().openings() == mode);
      var encoded = codec.encodeStart(ops, selected.options()).getOrThrow();
      require(encoded.getAsJsonObject().has("surface_openings") == (mode != 0));
      require(codec.parse(ops, encoded).getOrThrow().equals(selected.options()));
      require(new ReliefScreen(advanced).result().equals(selected));
    }
    for (int invalid : new int[] {-1, 4}) {
      var input = new com.google.gson.JsonObject();
      input.addProperty("surface_openings", invalid);
      require(codec.parse(ops, input).error().isPresent());
    }
    var disabled =
        codec
            .parse(
                ops,
                com.google.gson.JsonParser.parseString(
                    "{\"geology\":{\"faults\":0},\"surface_openings\":2}"))
            .getOrThrow();
    var quiet = new TerrainScreen(null, new TerrainScreen.Draft(disabled, 0, true));
    field.set(quiet, font);
    quiet.width = 320;
    quiet.height = 180;
    quiet.init();
    layout(quiet);
    var inactive =
        quiet.children().stream()
            .filter(CycleButton.class::isInstance)
            .map(CycleButton.class::cast)
            .toList()
            .getLast();
    require(
        !inactive.active
            && inactive.getValue().equals(0)
            && quiet.draft().options().openings() == 2);
    System.out.println(
        "OPENINGS four modes, draft, missing field, invalid values and fault toggle passed");
    var dh = new HorizonScreen(null, descent.HorizonOptions.DEFAULT);
    field.set(dh, font);
    dh.width = 320;
    dh.height = 180;
    dh.init();
    layout(dh);
    require(dh.result().equals(descent.HorizonOptions.DEFAULT));
    var oceanLimit =
        dh.children().stream()
            .filter(Checkbox.class::isInstance)
            .map(Checkbox.class::cast)
            .filter(c -> c.getMessage().getString().contains("below Y 0"))
            .findFirst()
            .orElseThrow();
    require(oceanLimit.selected() && oceanLimit.active && !dh.result().enabled());
    oceanLimit.onPress();
    require(!dh.result().oceanFloorLimit() && !dh.result().ocean() && !dh.result().enabled());
    require(new HorizonScreen(null, dh.result()).result().equals(dh.result()));
    oceanLimit.onPress();
    require(dh.result().equals(descent.HorizonOptions.DEFAULT));
    require(
        ReliefScreen.preset(3).size() == 2 && ReliefScreen.preset(5).options().thickness() == 512);
    System.out.println("PRESETS five pages, presets, slider drafts and DH layout passed");
    var sliders =
        advanced.children().stream()
            .filter(Steps.class::isInstance)
            .map(Steps.class::cast)
            .toList();
    var toggles =
        advanced.children().stream()
            .filter(Checkbox.class::isInstance)
            .map(Checkbox.class::cast)
            .toList();
    require(advanced.draft().equals(initial) && toggles.size() == 4 && sliders.size() == 2);
    sliders.get(0).keyPressed(262, 0, 0);
    sliders.get(1).keyPressed(262, 0, 0);
    require(
        advanced.draft().options().frequency() == 105
            && advanced.draft().options().thickness() == 320);
    for (var toggle : toggles) toggle.onPress();
    require(
        !advanced.draft().integrated()
            && !sliders.get(1).active
            && !advanced.draft().options().rivers()
            && !advanced.draft().options().ores()
            && !advanced.draft().options().biomes());
    require(initial.options().equals(descent.TerrainOptions.DEFAULT));
    System.out.println(
        "ADVANCED staged terrain, two sliders, four checkboxes and compact layout passed");
    for (int pass = 0; pass < 7; pass++) {
      var result = new AtomicReference<WorldTypeEntry>();
      var closed = new AtomicInteger();
      var menu =
          new WorldTypeMenu(
              parent, anchor, entries, entries.get(0), result::set, closed::incrementAndGet);
      field.set(menu, font);
      menu.width = parent.width;
      menu.height = parent.height;
      menu.init();
      layout(menu);
      var labels =
          menu.children().stream()
              .filter(StringWidget.class::isInstance)
              .map(StringWidget.class::cast)
              .toList();
      require(labels.size() == 4 && !labels.get(2).visible && !labels.get(3).visible);
      var boxes =
          menu.children().stream()
              .filter(Checkbox.class::isInstance)
              .map(Checkbox.class::cast)
              .toList();
      var buttons =
          menu.children().stream()
              .filter(Button.class::isInstance)
              .map(Button.class::cast)
              .toList();
      var done = buttons.get(buttons.size() - 2);
      require(boxes.size() == 2 && !boxes.get(0).visible && !boxes.get(1).visible);
      menu.setFocused(buttons.get(0));
      require(menu.keyPressed(264, 0, 0) && menu.getFocused() == buttons.get(1));
      buttons.get(1).onPress();
      require(
          boxes.get(0).visible
              && boxes.get(1).visible
              && !boxes.get(0).selected()
              && boxes.get(1).selected());
      layout(menu);
      require(labels.get(2).visible && labels.get(3).visible);
      var coast = labels.get(2).getMessage();
      var nether = labels.get(3).getMessage();
      boxes.get(0).onPress();
      boxes.get(1).onPress();
      require(
          !labels.get(2).getMessage().equals(coast) && !labels.get(3).getMessage().equals(nether));
      layout(menu);
      require(result.get() == null);
      switch (pass) {
        case 0 -> {
          done.onPress();
          require(result.get() == entries.get(4));
        }
        case 1 -> {
          menu.mouseClicked(0, 0, 0);
          require(result.get() == null);
        }
        case 2 -> {
          buttons.getLast().onPress();
          require(result.get() == null);
        }
        case 3 -> {
          require(menu.keyPressed(269, 0, 0));
          require(menu.keyPressed(268, 0, 0) && menu.getFocused() == buttons.getFirst());
          for (int i = 0; i < 30; i++) menu.keyPressed(264, 0, 0);
          ((Button) menu.getFocused()).onPress();
          require(!boxes.get(0).visible);
          done.onPress();
          require(result.get() == entries.getLast());
        }
        case 5 -> {
          require(menu.keyPressed(256, 0, 0));
          require(result.get() == null);
        }
        case 6 -> {
          menu.mouseScrolled(60, 150, 0, -1);
          require(boxes.get(0).visible && boxes.get(0).selected());
          buttons.get(1).onPress();
          require(!boxes.get(0).visible);
          done.onPress();
          require(result.get() == entries.get(6));
        }
        case 4 -> {
          buttons.get(0).onPress();
          done.onPress();
          require(result.get() == null);
        }
      }
      require(closed.get() == 1);
    }
    System.out.println(
        "WORLD MENU four variants, modded entries, filtered presets, layout, checkboxes, keyboard,"
            + " cancel and apply passed");
  }
}
