package testmod;

import static testmod.Probe.require;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

final class GuideProbe {
  static Probe.TestPlayer player(ServerLevel l, String name) {
    return new Probe.TestPlayer(l, new GameProfile(UUID.randomUUID(), name));
  }

  static void join(ServerPlayer p) {
    NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(p));
  }

  static void tick(ServerPlayer p) {
    p.tickCount += 20;
    NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(p));
  }

  static void check(ServerLevel level) {
    var id = ResourceLocation.parse("descent:field_guide");
    var book = BuiltInRegistries.ITEM.get(id);
    require(
        book instanceof descent.exploration.FieldGuide
            && level.getRecipeManager().byKey(id).isPresent(),
        "guide registration");
    var a = player(level, "Reader");
    join(a);
    var inv = a.getInventory();
    require(inv.countItem(book) == 1, "first login");
    var held = a.getMainHandItem();
    require(
        held.is(book)
            && held.use(level, a, InteractionHand.MAIN_HAND).getObject() == held
            && inv.countItem(book) == 1,
        "non-consuming");
    join(a);
    require(inv.countItem(book) == 1, "duplicate on relog");
    inv.clearContent();
    descent.exploration.Journal.note(a, "scanned");
    var pages =
        new ArrayList<>(descent.exploration.GuidePages.build(level.getMinBuildHeight(), -750));
    descent.exploration.FieldNotes.journal(pages, descent.exploration.Journal.read(a));
    descent.exploration.FieldNotes.recipes(pages, level);
    var reached = new HashSet<Integer>();
    var pending = new ArrayDeque<Integer>();
    pending.add(1);
    int[] hovers = {0};
    while (!pending.isEmpty()) {
      int i = pending.remove();
      if (!reached.add(i)) continue;
      pages
          .get(i - 1)
          .visit(
              (style, part) -> {
                if (style.getClickEvent() != null)
                  pending.add(Integer.parseInt(style.getClickEvent().getValue()));
                if (style.getHoverEvent() != null) hovers[0]++;
                return Optional.empty();
              },
              net.minecraft.network.chat.Style.EMPTY);
    }
    require(
        reached.size() == pages.size() && hovers[0] > (ModulesProbe.full() ? 80 : 12),
        "recipe page graph " + reached.size() + "/" + pages.size() + " " + hovers[0]);
    System.out.println(
        "PROBE interactive recipes, journal, "
            + reached.size()
            + " linked pages and "
            + hovers[0]
            + " hover targets");
    var tag = a.saveWithoutId(new CompoundTag());
    var loaded = new Probe.TestPlayer(level, a.getGameProfile());
    loaded.load(tag);
    join(loaded);
    require(loaded.getInventory().countItem(book) == 0, "lost guide replaced on relog");
    var respawn = new Probe.TestPlayer(level, a.getGameProfile());
    respawn.restoreFrom(loaded, false);
    join(respawn);
    require(descent.exploration.Journal.read(respawn).getBoolean("scanned"), "journal lost");

    require(respawn.getInventory().countItem(book) == 0, "death reset");
    var b = player(level, "Packed");
    var bags = b.getInventory();
    for (int i = 0; i < 36; i++) bags.setItem(i, new ItemStack(Items.STONE, 64));
    join(b);
    tick(b);
    require(bags.countItem(book) == 0 && bags.countItem(Items.STONE) == 36 * 64, "full inventory");
    bags.setItem(31, ItemStack.EMPTY);
    tick(b);
    tick(b);
    require(
        bags.getItem(31).is(book)
            && bags.countItem(book) == 1
            && bags.countItem(Items.STONE) == 35 * 64,
        "deferred delivery");
    var c = player(level, "Prepared");
    c.getInventory().setItem(8, new ItemStack(book));
    join(c);
    require(c.getInventory().countItem(book) == 1, "pre-equipped guide");
    var machine = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "Machine"));
    join(machine);
    require(machine.getInventory().countItem(book) == 0, "automation got a guide");
    System.out.println(
        "PROBE guide first login, item use, saved relog, death, full inventory, existing copy and"
            + " automation");
  }
}
