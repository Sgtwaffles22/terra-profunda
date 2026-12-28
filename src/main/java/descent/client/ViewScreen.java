package descent.client;

import descent.ClientPreferences;
import descent.OceanMask;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** Stage edits locally so a drag never rebuilds the terrain renderer. */
public final class ViewScreen extends Screen {
  private static KeyMapping shortcut;
  private final Screen parent;

  descent.HorizonOptions horizons = descent.HorizonOptions.current();
  private OceanMask.Visibility water = ClientPreferences.visibility();
  private int left, top;
  private static final int GOLD = 0xffffc47a, TEAL = 0xff87ead6;

  public static void register(IEventBus bus, ModContainer container) {
    container.registerExtensionPoint(
        IConfigScreenFactory.class, (mod, parent) -> new ViewScreen(parent));
    Horizons.register();
    OceanRenderer.register();
    WorldTypeMenu.register();
    bus.addListener(ViewScreen::keys);
    NeoForge.EVENT_BUS.addListener(ViewScreen::tickKeys);
  }

  private static void keys(RegisterKeyMappingsEvent event) {
    shortcut = new KeyMapping("key.descent.view", -1, "key.categories.misc");
    event.register(shortcut);
  }

  private static void tickKeys(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    while (shortcut != null && shortcut.consumeClick()) {
      if (mc.screen == null && mc.player != null) mc.setScreen(new ViewScreen(null));
    }
  }

  private static Component text(String key, Object... args) {
    return Component.translatable("descent.view." + key, args);
  }

  private ViewScreen(Screen parent) {
    super(text("title"));
    this.parent = parent;
  }

  protected void init() {
    left = (width - 284) / 2;
    top = (height - 162) / 2;
    addRenderableWidget(
            new Steps(
                left + 12,
                top + 29,
                260,
                14,
                (water.depth() - 48) / 8,
                n -> text("visibility", 48 + n * 8),
                n -> water = new OceanMask.Visibility(48 + n * 8, water.darkness())))
        .setTooltip(Tooltip.create(text("visibilityTip")));
    addRenderableWidget(
            new Steps(
                left + 12,
                top + 53,
                260,
                25,
                (water.darkness() - 25) / 5,
                n -> text("darkness", 25 + n * 5),
                n -> water = new OceanMask.Visibility(water.depth(), 25 + n * 5)))
        .setTooltip(Tooltip.create(text("darknessTip")));
    addRenderableWidget(
        Button.builder(
                Component.literal("Distant Horizons…"),
                b -> minecraft.setScreen(new HorizonScreen(this, horizons)))
            .bounds(left + 12, top + 79, 260, 20)
            .build());
    addRenderableWidget(
        Button.builder(
                text("reset"),
                b -> {
                  water = OceanMask.Visibility.DEFAULT;
                  horizons = descent.HorizonOptions.DEFAULT;
                  rebuildWidgets();
                })
            .bounds(left + 12, top + 130, 82, 20)
            .build());
    addRenderableWidget(
        Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
            .bounds(left + 101, top + 130, 82, 20)
            .build());
    addRenderableWidget(
                Button.builder(
                        CommonComponents.GUI_DONE,
                        b -> {
                          ClientPreferences.save(water);
                          horizons.save();
                          onClose();
                        })
                    .bounds(left + 190, top + 130, 82, 20)
                    .build())
            .active =
        ClientPreferences.loaded();
  }

  public void onClose() {
    minecraft.setScreen(parent);
  }

  public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
    super.renderBackground(g, mx, my, delta);
    g.fill(left, top, left + 284, top + 162, 0xff14212b);
    g.renderOutline(left, top, 284, 162, 0xffb17a46);
    g.drawCenteredString(font, title, left + 142, top + 10, GOLD);
    g.drawCenteredString(font, Horizons.status(), left + 142, top + 108, TEAL);
  }
}
