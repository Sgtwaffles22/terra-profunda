package descent.exploration.client;

import descent.Depth;
import descent.exploration.*;
import descent.exploration.FieldNotes;
import descent.exploration.GuidePages;
import descent.exploration.Journal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class GuideReader {
  public static void open(Player player) {
    var level = player.level();
    int floor =
        level.dimension() == Level.OVERWORLD && Depth.matches(level)
            ? level.getMinBuildHeight()
            : 0;
    var pages =
        new java.util.ArrayList<>(
            GuidePages.build(floor, player.getBlockY(), Depth.hadal(level), Depth.separate(level)));
    FieldNotes.journal(pages, Journal.read(player));
    FieldNotes.recipes(pages, level);
    Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
  }

  private GuideReader() {}
}
