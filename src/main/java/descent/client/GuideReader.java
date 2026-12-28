package descent.client;

import descent.Depth;
import descent.GuidePages;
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
    var pages = GuidePages.build(floor, player.getBlockY());
    Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.BookAccess(pages)));
  }

  private GuideReader() {}
}
