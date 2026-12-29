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
  // A row of ores, one of drops, then nine pieces for each new family.
  private static final List<String> ORDER =
      List.of(
          "verdite_ore",
          "violet_opal_ore",
          "rime_ore",
          "bloodstone_ore",
          "ghostglass_ore",
          "sunheart_ore",
          "echo_opal_ore",
          "opal_prism",
          "depth_gauge",
          "verdite_shard",
          "violet_opal_shard",
          "rime_shard",
          "bloodstone_shard",
          "ghostglass_shard",
          "sunheart_shard",
          "echo_opal_shard",
          "inlay_pattern",
          "echo_pattern");
  private static final java.util.Map<String, Integer> POSITIONS = new java.util.HashMap<>();

  static void register(IEventBus bus, DeferredRegister.Items items) {
    for (var key : ORDER) POSITIONS.put(key, POSITIONS.size());
    for (var key : descent.gear.Equipment.names()) POSITIONS.putIfAbsent(key, POSITIONS.size());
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
    return POSITIONS.getOrDefault(name, Integer.MAX_VALUE);
  }
}
