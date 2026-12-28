package descent.exploration;

import descent.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** A snapshot taken at book open. Only local book navigation and item hovers are emitted. */
public final class FieldNotes {
  private static MutableComponent label(String s) {
    return Component.literal(s).withColor(0x8d3219);
  }

  private static MutableComponent link(String s, int page) {
    return Component.literal(s)
        .withStyle(
            st ->
                st.withColor(0x075352)
                    .withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, "" + page)));
  }

  private static String shortName(String name) {
    return name.length() <= 16 ? name : name.substring(0, 15) + "…";
  }

  private static void check(MutableComponent page, CompoundTag journal, String key, String name) {
    boolean yes = journal.getBoolean(key);
    page.append(
        Component.literal((yes ? "[x] " : "[ ] ") + name + "\n")
            .withColor(yes ? 0x075352 : 0x503f3a));
  }

  private static void log(
      List<Component> pages, List<String> entries, int perPage, String title, int home) {
    if (entries.isEmpty()) entries.add("No entries yet");
    for (int i = 0; i < entries.size(); i += perPage) {
      var page = label(title + "\n\n");
      for (int j = i; j < Math.min(entries.size(), i + perPage); j++)
        page.append(Component.literal(entries.get(j) + "\n").withColor(0x362334));
      page.append("\n").append(link("Journal", home));
      if (i + perPage < entries.size()) page.append("   ").append(link("More >", pages.size() + 2));
      pages.add(page);
    }
  }

  public static void journal(List<Component> pages, CompoundTag tag) {
    var cover = (MutableComponent) pages.getFirst();
    int index = pages.size() + 1;
    cover.append(link("Journal", index)).append("  ");
    var page =
        label("Journal\n")
            .append("Deepest Y " + (tag.contains("Low") ? tag.getInt("Low") : "?") + "\n");
    pages.add(page);
    boolean machines = GuidePages.loaded("industry"),
        town = GuidePages.loaded("inhabitants"),
        mobs = GuidePages.loaded("creatures");
    var quests = label("Fieldwork\n\n");
    for (String row :
        new String[] {
          "scanned:Scan ore",
          "drilled:Drill a hole",
          "bored:Bore a shaft",
          "rode:Ride a lift",
          "traded:Trade",
          "workshop:Claim works",
          "shipped:Ship iron",
          "heart:Vault heart"
        }) {
      String[] pair = row.split(":");
      if (pair[0].equals("heart") || (pair[0].equals("traded") ? town : machines))
        check(quests, tag, pair[0], pair[1]);
    }
    page.append(link("Fieldwork", pages.size() + 1)).append("\n");
    pages.add(quests.append("\n").append(link("Journal", index)));
    var towns = new ArrayList<String>();
    var biomes = new ArrayList<String>();
    for (var key : new TreeSet<>(tag.getAllKeys())) {
      if (key.startsWith("town.")) {
        var pos = BlockPos.of(Long.parseLong(key.substring(5)));
        String name =
            new String[] {
                  "Miner's Outpost",
                  "Crystal Haven",
                  "Ironforge City",
                  "Frosthold",
                  "Ember Citadel",
                  "Forgotten Capital"
                }
                [tag.getInt(key)];
        towns.add(name + "\n" + pos.getX() + " " + pos.getY() + " " + pos.getZ());
      } else if (key.startsWith("biome."))
        biomes.add(shortName(key.substring(key.indexOf(':') + 1).replace('_', ' ')));
    }
    if (town) {
      page.append(link("Towns (" + towns.size() + ")", pages.size() + 1)).append("\n");
      log(pages, towns, 3, "Town coordinates", index);
    }
    page.append(link("Biomes (" + biomes.size() + ")", pages.size() + 1)).append("\n");
    log(pages, biomes, 8, "Biomes seen", index);
    if (machines) {
      page.append(link("Rail atlas", pages.size() + 1)).append("\n");
      railway(pages, tag, index);
    }
    if (mobs) {
      page.append("Bosses\n");
      check(page, tag, "lost_foreman", "Lost Foreman");
      check(page, tag, "iron_sovereign", "Iron Sovereign");
      check(page, tag, "cinder_king", "Cinder King");
      check(page, tag, "iron_colossus", "Iron Colossus");
    }
    page.append(link("Home", 1));
  }

  private static void railway(List<Component> pages, CompoundTag t, int journal) {
    int atlas = pages.size() + 1;
    var hub = label("Rail atlas\n\n");
    pages.add(hub);
    var yards = new ArrayList<String>();
    var routes = new ArrayList<String>();
    for (String k : new TreeSet<>(t.getAllKeys())) {
      if (k.startsWith("works."))
        yards.add(
            BlockPos.of(Long.parseLong(k.substring(6))).toShortString()
                + "\nStage "
                + t.getInt(k)
                + "/3");
      if (k.startsWith("rail.")) routes.add(k);
    }
    hub.append(link("Town projects", pages.size() + 1)).append("\n");
    log(pages, yards, 2, "Town projects", atlas);
    hub.append(link("Line map", pages.size() + 1)).append("\n\n");
    hub.append("Rides on demand\nFreight every\n600 game ticks.\n\n")
        .append(link("Journal", journal));
    if (routes.isEmpty())
      pages.add(
          label("Line map\n\nRide a train to log a line here.\n\n")
              .append(link("Rail atlas", atlas)));
    for (int i = 0; i < routes.size(); i++) {
      String key = routes.get(i);
      var from = BlockPos.of(Long.parseLong(key.substring(5)));
      var to = BlockPos.of(t.getLong(key));
      int dx = to.getX() - from.getX(), dz = to.getZ() - from.getZ();
      String dir = (dz < 0 ? "N" : dz > 0 ? "S" : "") + (dx < 0 ? "W" : dx > 0 ? "E" : "");
      var map = label("Line " + (i + 1) + " / " + routes.size() + "\n");
      int line = pages.size() + 1;
      map.append(link("A", line + 1)).append(" ---- " + dir + " ---- ").append(link("B", line + 2));
      map.append("\n\nA  " + from.toShortString() + "\nB  " + to.toShortString() + "\n\n");
      map.append(link("Atlas", atlas));
      if (i + 1 < routes.size()) map.append("   ").append(link("Next >", line + 3));
      pages.add(map);
      for (var pos : new BlockPos[] {from, to}) {
        pages.add(
            label(
                    "Depot "
                        + (pos == from ? "A" : "B")
                        + "\n\n"
                        + pos.above(3).toShortString()
                        + "\n\nUse for a ride.\nSneak to send\nwarehouse stock.\n\n")
                .append(link("Map", line))
                .append("  ")
                .append(link("Atlas", atlas)));
      }
    }
  }

  private record Plan(ItemStack result, CraftingRecipe recipe) {}

  private static MutableComponent item(ItemStack stack, String text, Integer page) {
    var c = page == null ? Component.literal(text).withColor(0x362334) : link(text, page);
    return c.withStyle(
        s ->
            s.withHoverEvent(
                new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(stack))));
  }

  public static void recipes(List<Component> pages, Level level) {
    var plans = new ArrayList<Plan>();
    for (var h : level.getRecipeManager().getRecipes())
      if (h.id().getNamespace().equals("descent") && h.value() instanceof CraftingRecipe r) {
        var out = r.getResultItem(level.registryAccess());
        if (!out.isEmpty() && r.getIngredients().size() <= 9) plans.add(new Plan(out, r));
      }
    plans.sort(Comparator.comparing(p -> p.result.getHoverName().getString()));
    int index = pages.size() + 1;
    ((MutableComponent) pages.getFirst()).append(link("Recipes", index));
    int count = Math.max(1, (plans.size() + 7) / 8);
    var lookup = new HashMap<Item, Integer>();
    for (int i = 0; i < plans.size(); i++)
      lookup.put(plans.get(i).result.getItem(), index + count + i);
    for (int i = 0; i < count; i++) {
      var menu = label("Recipes  " + (i + 1) + "/" + count + "\n\n");
      for (int n = i * 8; n < Math.min(plans.size(), 8 * i + 8); n++) {
        var out = plans.get(n).result;
        menu.append(item(out, shortName(out.getHoverName().getString()), index + count + n))
            .append("\n");
      }
      if (plans.isEmpty()) menu.append("No recipes loaded\n");
      menu.append("\n").append(link("Home", 1));
      if (i > 0) menu.append("   ").append(link("<", index + i - 1));
      if (i + 1 < count) menu.append("   ").append(link("More >", index + i + 1));
      pages.add(menu);
    }
    int id = 0;
    for (var plan : plans) {
      var r = plan.recipe;
      var out = plan.result;
      var page = item(out, shortName(out.getHoverName().getString()), null).append("\n");
      var cells = r.getIngredients();
      int width = r instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
      page.append(
          label(
              (r instanceof ShapedRecipe ? "Grid" : "Any order") + "   x" + out.getCount() + "\n"));
      for (int n = 0; n < 9; n++) {
        int i = n / 3 * width + n % 3;
        var choices = n % 3 >= width || i >= cells.size() ? null : cells.get(i).getItems();
        if (choices == null || choices.length == 0) page.append("  -  ");
        else {
          var ingredient = choices[0];
          page.append(item(ingredient, " [" + (n + 1) + "] ", lookup.get(ingredient.getItem())));
        }
        if (n % 3 == 2) page.append("\n");
      }
      page.append("\nHover a number\nfor the item.\nTeal opens its\nrecipe.\n\n")
          .append(link("Recipes", index + id++ / 8))
          .append("  ")
          .append(link("Home", 1));
      pages.add(page);
    }
  }

  private FieldNotes() {}
}
