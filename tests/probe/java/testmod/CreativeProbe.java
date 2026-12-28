package testmod;

import static testmod.Probe.require;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;

final class CreativeProbe {
  static void check(ServerLevel level) {
    var registry = BuiltInRegistries.ITEM;
    var tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.parse("descent:main"));
    require(tab != null && tab.getType() == CreativeModeTab.Type.CATEGORY, "missing creative tab");
    require(
        tab.getIconItem().is(registry.get(ResourceLocation.parse("descent:verdite_ore"))),
        "wrong icon");
    var expected = new HashSet<Item>();
    for (var id : registry.keySet())
      if (id.getNamespace().equals("descent")) expected.add(registry.get(id));
    require(expected.size() >= 15, "incomplete registrations");
    for (boolean operator : new boolean[] {false, true, false}) {
      CreativeModeTabs.tryRebuildTabContents(
          level.enabledFeatures(), operator, level.registryAccess());
      var actual = new LinkedHashSet<Item>();
      var eggs = new HashSet<String>();
      for (var stack : tab.getDisplayItems()) {
        var item = stack.getItem();
        require(stack.getCount() == 1 && actual.add(item), "duplicate " + item);
        require(CreativeModeTabs.searchTab().contains(stack), "not searchable " + item);
        if (item instanceof SpawnEggItem egg) {
          var type = egg.getType(stack);
          var id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
          require(
              id.getNamespace().equals("descent")
                  && registry.getKey(item).getPath().equals(id.getPath() + "_spawn_egg"),
              "egg binding " + id);
          require(SpawnEggItem.byId(type) == egg, "egg lookup " + id);
          eggs.add(id.getPath());
        }
      }
      require(
          !ModulesProbe.full()
              || eggs.equals(
                  Set.of(
                      "frost_weaver",
                      "lantern_moth",
                      "shale_grazer",
                      "gloam_stalker",
                      "ember_wisp",
                      "lost_foreman",
                      "cinder_king",
                      "miner",
                      "machinist",
                      "mining_foreman",
                      "engineer",
                      "blacksmith",
                      "cartographer",
                      "settlement_guard",
                      "deep_merchant",
                      "hollowed",
                      "ironbound_raider",
                      "ashen_legion",
                      "iron_sovereign",
                      "train_conductor",
                      "station_master",
                      "quartermaster",
                      "construction_worker",
                      "industrial_engineer",
                      "railway_guard",
                      "tunnel_crawler",
                      "scrap_golem",
                      "rail_stalker",
                      "iron_colossus")),
          "missing eggs");
      require(expected.equals(actual), "wrong tab entries " + actual);
      var rows = actual.stream().map(i -> registry.getKey(i).getPath()).toList();
      if (ModulesProbe.full())
        for (int x = 0; x < 6; x++)
          require(
              rows.get(x).endsWith("_ore")
                  && rows.get(x).replace("_ore", "_shard").equals(rows.get(x + 9)),
              "unpaired mineral");
    }
    System.out.println(
        "PROBE Creative tab, "
            + expected.size()
            + " unique items, search, egg mappings and permission rebuilds");
  }
}
