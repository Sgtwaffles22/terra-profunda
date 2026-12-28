package descent;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class DescentTab {
  // Nine columns. Each ore sits directly above its shard. New registrations follow these rows.
  private static final List<String> ORDER =
      List.of(
          "verdite_ore",
          "violet_opal_ore",
          "rime_ore",
          "bloodstone_ore",
          "ghostglass_ore",
          "sunheart_ore",
          "foreman_pick",
          "cinder_blade",
          "descent_boots",
          "verdite_shard",
          "violet_opal_shard",
          "rime_shard",
          "bloodstone_shard",
          "ghostglass_shard",
          "sunheart_shard",
          "deepsteel_ingot",
          "foreman_seal",
          "cinder_crown",
          "lift_station",
          "lift_panel",
          "freight_dock",
          "lift_winch",
          "resonance_bell",
          "frost_weaver_spawn_egg",
          "ember_wisp_spawn_egg",
          "lost_foreman_spawn_egg",
          "cinder_king_spawn_egg");

  static void register(IEventBus bus, DeferredRegister.Items items) {
    var tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "descent");
    tabs.register(
        "main",
        () ->
            CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.descent.main"))
                .icon(() -> new ItemStack(Descent.ore(0)))
                .displayItems(
                    (params, output) ->
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.entrySet().stream()
                            .filter(
                                entry -> entry.getKey().location().getNamespace().equals("descent"))
                            .sorted(
                                Comparator.comparingInt(
                                    entry -> position(entry.getKey().location().getPath())))
                            .forEachOrdered(entry -> output.accept(entry.getValue())))
                .build());
    tabs.register(bus);
  }

  private static int position(String name) {
    int slot = ORDER.indexOf(name);
    return slot < 0 ? ORDER.size() : slot;
  }

  private DescentTab() {}
}
