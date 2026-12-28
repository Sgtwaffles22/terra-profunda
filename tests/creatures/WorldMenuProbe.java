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
      require(options.size() == 6 && options.result().equals(id));
      require(options.hadal(options.selected()) == (i >= 1 && i <= 4));
      options.choose(1);
      for (boolean large : new boolean[] {true, false})
        for (boolean integrated : new boolean[] {true, false}) {
          options.large(large);
          options.integrated(integrated);
          require(options.result().equals(presets.get((large ? 3 : 1) + (integrated ? 0 : 1))));
          options.choose(4);
          require(options.result().equals("other:hadal"));
          options.choose(1);
          require(options.large() == large && options.integrated() == integrated);
        }
    }
    var filtered = new ArrayList<>(presets);
    filtered.remove(3);
    var limited = new WorldChoices<>(filtered, "minecraft:debug_all_block_states", v -> v);
    require(limited.result() == null && limited.size() == filtered.size());
    for (int i = 0; i < filtered.size(); i++) {
      limited.choose(i);
      require(!limited.hadal(i) && limited.result().equals(filtered.get(i)));
    }
    for (int h : new int[] {180, 240, 300, 450, 1080})
      for (int count : new int[] {1, 6, 12, 83}) {
        var b = WorldChoices.Layout.at(320, h, 132, 96, count);
        require(b.x() >= 0 && b.x() + b.width() <= 320 && b.y() >= 0 && b.y() + b.height() <= h);
        require(b.visible() >= 1 && b.visible() <= count);
      }
  }

  public static void main(String[] args) throws Exception {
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
      boxes.get(0).onPress();
      boxes.get(1).onPress();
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
          require(result.get() == entries.get(5));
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
