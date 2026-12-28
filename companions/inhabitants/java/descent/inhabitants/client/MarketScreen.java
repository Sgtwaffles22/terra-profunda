package descent.inhabitants.client;

import descent.inhabitants.*;
import descent.inhabitants.Guild;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ScreenEvent;

final class MarketScreen extends MerchantScreen {
  private final ResourceLocation skin;

  private MarketScreen(MerchantScreen old, String id) {
    super(old.getMenu(), Minecraft.getInstance().player.getInventory(), old.getTitle());
    skin = ResourceLocation.parse("descent:textures/gui/shop_" + id + ".png");
  }

  static void open(ScreenEvent.Opening e) {
    if (e.getNewScreen() instanceof MerchantScreen screen
        && !(screen instanceof MarketScreen)
        && screen.getTitle().getContents() instanceof TranslatableContents tr) {
      for (var id : Guild.JOBS)
        if (tr.getKey().equals("descent.shop." + id)) {
          e.setNewScreen(new MarketScreen(screen, id));
          return;
        }
    }
  }

  @Override
  protected void renderBg(GuiGraphics g, float pt, int x, int y) {
    g.blit(skin, leftPos, topPos, 0, 0, 276, 166, 276, 166);
    int step = (int) (System.currentTimeMillis() / 60 % 18);
    g.fill(leftPos + 188 + step, topPos + 44, leftPos + 190 + step, topPos + 46, 0xffffefb4);
    if (!menu.getOffers().isEmpty() && menu.getOffers().getFirst().isOutOfStock())
      g.fill(leftPos + 6, topPos + 16, leftPos + 9, topPos + 31, 0xffcf5535);
  }

  @Override
  protected void renderLabels(GuiGraphics g, int mx, int my) {
    g.drawString(font, Component.translatable("descent.market"), 11, 6, 0xf2c66b, false);
    g.drawString(font, title, 109, 6, 0xffdfa4, false);
    g.drawString(font, Component.translatable("descent.task"), 109, 22, 0xbde9d0, false);
    g.drawString(font, Component.translatable("descent.rank"), 109, 66, 0xffcc85, false);
  }
}
