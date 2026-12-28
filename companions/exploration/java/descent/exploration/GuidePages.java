package descent.exploration;

import descent.*;
import java.util.*;
import net.minecraft.network.chat.*;

/** Keep client classes out of page composition so the server probe can validate every link. */
public final class GuidePages {
  private static final int TEAL = 0x075352, INK = 0x362334, RUST = 0x8D3219;
  private static final String[][] CHAPTERS = {
    {"pack", "dig", "minerals", "wild", "towns", "charts", "jobs", "mill", "ironforge"},
    {"station", "clear", "shaft", "panel", "freight", "power", "steel", "bell", "duel"},
    {"cross", "hazards", "portal", "deep", "vault", "seals", "heart", "reef", "upgrade"},
    {"survey", "drill", "borer", "brace", "cut", "crew", "transport", "factory", "contract"},
    {
      "railworks",
      "hcut",
      "tracklay",
      "motors",
      "traffic",
      "linehaul",
      "pallet",
      "projects",
      "ruins"
    }
  };

  private static MutableComponent text(String key, Object... args) {
    return Component.translatable("descent.guide." + key, args);
  }

  private static MutableComponent heading(String key) {
    return text(key).withStyle(s -> s.withBold(true).withColor(RUST));
  }

  private static MutableComponent link(String key, int page) {
    return text(key)
        .withStyle(
            s ->
                s.withColor(TEAL)
                    .withUnderlined(true)
                    .withClickEvent(
                        new ClickEvent(ClickEvent.Action.CHANGE_PAGE, Integer.toString(page))));
  }

  public static List<Component> build(int floor, int y) {
    return build(floor, y, false, false);
  }

  public static List<Component> build(int floor, int y, boolean hadal, boolean separate) {
    return build(
        floor, y, loaded("industry"), loaded("inhabitants"), loaded("creatures"), hadal, separate);
  }

  static boolean loaded(String name) {
    return net.neoforged.fml.ModList.get().isLoaded("descent_" + name);
  }

  public static List<Component> build(
      int floor,
      int y,
      boolean machines,
      boolean towns,
      boolean mobs,
      boolean hadal,
      boolean separate) {
    return build(floor, y, machines, towns, mobs, hadal, separate, Depth.HADAL_TOP);
  }

  public static List<Component> build(int floor, int y, net.minecraft.world.level.Level level) {
    return build(
        floor,
        y,
        loaded("industry"),
        loaded("inhabitants"),
        loaded("creatures"),
        Depth.hadal(level),
        Depth.separate(level),
        Depth.netherTop(level));
  }

  private static List<Component> build(
      int floor,
      int y,
      boolean machines,
      boolean towns,
      boolean mobs,
      boolean hadal,
      boolean separate,
      int top) {
    String boundary = Integer.toString(separate ? Depth.HADAL_TOP : top);
    String safe = Integer.toString((separate ? Depth.HADAL_TOP : top) + 1);
    boolean expanded = floor == Depth.BEYOND;
    var pages = new ArrayList<Component>();
    var start =
        Component.empty()
            .withColor(INK)
            .append(heading("cover"))
            .append("\n")
            .append(text("subtitle"))
            .append("\n\n")
            .append(text(floor == 0 ? "away" : "depth", Integer.toString(y)))
            .append("\n")
            .append(text(expanded ? "expanded" : floor == Depth.ORIGINAL ? "classic" : "return"))
            .append("\n\n");
    pages.add(start);
    for (int i = 0; i < CHAPTERS.length; i++) {
      if (i >= 3 && !machines) continue;
      var chapter = i == 1 && !machines ? "gear" : "chapter" + i;
      start.append(link(chapter, pages.size() + 1)).append("\n");
      int index = pages.size() + 1;
      var menu = Component.empty().withColor(INK).append(heading(chapter)).append("\n\n");
      pages.add(menu);
      var topics = new ArrayList<>(List.of(CHAPTERS[i]));
      if (i == 0 && hadal) topics.set(1, "hadal");
      for (String topic : topics) {
        boolean available =
            switch (topic) {
              case "station", "clear", "shaft", "panel", "freight", "power" -> machines;
              case "towns", "charts", "jobs" -> towns;
              case "mill", "railworks", "projects" -> machines && towns;
              case "wild", "bell", "duel" -> mobs;
              case "ironforge", "ruins" -> machines && towns && mobs;
              case "upgrade" -> expanded;
              default -> true;
            };
        if (!available) continue;
        String key = !expanded && topic.equals("reef") ? "limit" : topic;
        String body =
            switch (key) {
              case "vault" -> machines && towns ? key : machines ? "vaultLift" : "vaultLadder";
              case "reef" -> machines ? key : "reefLadder";
              case "factory", "contract" -> towns ? key : key + "Solo";
              default -> key;
            };
        if (separate
            && java.util.Set.of("hadal", "cross", "hazards", "portal", "deep", "heart")
                .contains(key)) {
          if (key.equals("cross") || key.equals("deep")) key = "separate." + key;
          body = "separate." + body;
        } else if (hadal) {
          if (key.equals("cross")) key = "hadal.cross";
          body =
              switch (body) {
                case "minerals", "cross", "hazards", "portal", "deep", "duel", "charts", "vault" ->
                    "hadal." + body;
                default -> body;
              };
        }
        menu.append(link(key, pages.size() + 1)).append("\n");
        var page =
            Component.empty()
                .withColor(INK)
                .append(heading(key))
                .append("\n\n")
                .append(text(body + ".body", boundary, safe))
                .append("\n\n")
                .append(link("back", index))
                .append("   ")
                .append(link("home", 1));
        pages.add(page);
      }
      menu.append("\n").append(link("home", 1));
    }
    start.append(text("hint")).append("\n");
    return List.copyOf(pages);
  }

  private GuidePages() {}
}
