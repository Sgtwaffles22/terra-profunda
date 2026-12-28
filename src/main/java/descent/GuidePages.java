package descent;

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
      var chapter = "chapter" + i;
      start.append(link(chapter, pages.size() + 1)).append("\n");
      int index = pages.size() + 1;
      var menu = Component.empty().withColor(INK).append(heading(chapter)).append("\n\n");
      pages.add(menu);
      for (String topic : CHAPTERS[i]) {
        if (!expanded && topic.equals("upgrade")) continue;
        String key = !expanded && topic.equals("reef") ? "limit" : topic;
        menu.append(link(key, pages.size() + 1)).append("\n");
        var page =
            Component.empty()
                .withColor(INK)
                .append(heading(key))
                .append("\n\n")
                .append(text(key + ".body"))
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
