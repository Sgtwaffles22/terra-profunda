package descent.client;

import descent.exploration.GuidePages;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.StringSplitter;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.*;
import net.minecraft.util.FormattedCharSequence;

public class GuideLayout {
  public static void main(String[] args) throws Exception {
    var english = new HashMap<String, String>();
    try (var in =
        Files.newInputStream(Path.of("src/main/resources/assets/descent/lang/en_us.json"))) {
      Language.loadFromJson(in, english::put);
    }
    var original = Language.getInstance();
    Language.inject(
        new Language() {
          public String getOrDefault(String k, String fallback) {
            return english.getOrDefault(k, fallback);
          }

          public boolean has(String k) {
            return english.containsKey(k);
          }

          public boolean isDefaultRightToLeft() {
            return false;
          }

          public FormattedCharSequence getVisualOrder(FormattedText t) {
            return original.getVisualOrder(t);
          }
        });
    // Upper bounds for the English glyph advances, including one extra pixel for bold.
    var splitter =
        new StringSplitter(
            (c, s) ->
                (switch (c) {
                      case ' ' -> 4;
                      case '!', '.', 'i', ',' -> 2;
                      case 'l', '\'' -> 3;
                      case 't' -> 4;
                      case 'f', 'k', '<' -> 5;
                      default -> 6;
                    })
                    + (s.isBold() ? 1 : 0));
    boolean overflow = false;
    for (int mask = 0; mask < 24; mask++)
      for (int floor : new int[] {-2032, -2000, 0}) {
        var pages =
            GuidePages.build(
                floor,
                -2024,
                (mask & 1) != 0,
                (mask & 2) != 0,
                (mask & 4) != 0,
                mask >= 8 && floor == -2032,
                mask >= 16 && floor == -2032);
        var book = new BookViewScreen.BookAccess(pages);
        int n = book.getPageCount();
        if (mask == 7 && n != (floor == -2032 ? 51 : 50)) throw new AssertionError(n);
        var seen = new HashSet<Integer>();
        var todo = new ArrayDeque<Integer>();
        todo.add(1);
        while (!todo.isEmpty()) {
          int index = todo.remove();
          if (!seen.add(index)) continue;
          if (index < 1 || index > n) throw new AssertionError("link " + index);
          var page = book.getPage(index - 1);
          String t = page.getString();
          if (t.contains("descent.guide.") || t.contains("%s") || t.isBlank())
            throw new AssertionError(t);
          var lines = splitter.splitLines(page, 114, Style.EMPTY);
          if (lines.size() > 14) {
            System.out.println(
                "Overflow " + index + " " + lines.size() + " " + t.replace("\n", "|"));
            overflow = true;
          }
          page.visit(
              (style, part) -> {
                var click = style.getClickEvent();
                if (click != null) {
                  if (click.getAction() != ClickEvent.Action.CHANGE_PAGE)
                    throw new AssertionError("link type");
                  int destination = Integer.parseInt(click.getValue());
                  if (part.equals("Home") && destination != 1) throw new AssertionError("return");
                  if (!part.startsWith("<")
                      && !part.equals("Home")
                      && !book.getPage(destination - 1).getString().startsWith(part + "\n"))
                    throw new AssertionError("link " + part);
                  todo.add(destination);
                }
                return Optional.empty();
              },
              Style.EMPTY);
        }
        if (seen.size() != n) throw new AssertionError("unreachable");
        if (!book.getPage(0).getString().contains(floor == 0 ? "Outside" : "Y " + floor))
          throw new AssertionError("floor");
        System.out.println("GUIDE " + n + " reachable pages for floor " + floor);
      }
    if (overflow) throw new AssertionError("page height");
  }
}
