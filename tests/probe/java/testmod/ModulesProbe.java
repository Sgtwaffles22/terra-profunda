package testmod;

import static testmod.Probe.require;

import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

final class ModulesProbe {
  static final Set<String> selected =
      new HashSet<>(Arrays.asList(System.getProperty("descentprobe.modules", "").split(",")));

  static boolean has(String part) {
    return selected.contains(part);
  }

  static boolean full() {
    return selected.size() == 4;
  }

  static void check(ServerLevel l) {
    var markers =
        Map.of(
            "industry",
            "lift_station",
            "inhabitants",
            "survey_chart",
            "creatures",
            "resonance_bell",
            "exploration",
            "field_guide");
    markers.forEach(
        (mod, id) -> {
          require(
              net.neoforged.fml.ModList.get().isLoaded("descent_" + mod) == has(mod),
              "wrong module " + mod);
          require((Links.item(id) != Items.AIR) == has(mod), "item leak " + id);
        });
    require(
        Links.item("verdite_shard")
                .getDefaultInstance()
                .has(net.minecraft.core.component.DataComponents.FOOD)
            == has("exploration"),
        "shard effects");
    var structs = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
    require(structs.containsKey(Links.key("abyss_vault")) == has("exploration"), "vault leak");
    require(structs.containsKey(Links.key("miners_outpost")) == has("inhabitants"), "town leak");
    var mobs =
        l.registryAccess()
            .registryOrThrow(Registries.BIOME)
            .get(Links.key("frozen_abyss"))
            .getMobSettings()
            .getMobs(MobCategory.MONSTER)
            .unwrap();
    require(
        mobs.stream()
                .anyMatch(
                    s ->
                        BuiltInRegistries.ENTITY_TYPE
                            .getKey(s.type)
                            .equals(Links.key("frost_weaver")))
            == has("creatures"),
        "optional biome spawn");
    int entities =
        (int)
            BuiltInRegistries.ENTITY_TYPE.keySet().stream()
                .filter(k -> k.getNamespace().equals("descent"))
                .count();
    require(
        entities
            == (has("creatures") ? 15 : 0)
                + (has("inhabitants") ? 14 : 0)
                + (has("industry") ? 2 : 0),
        "entity count " + entities);
    if (has("inhabitants")) {
      for (String job :
          "miner engineer blacksmith cartographer settlement_guard deep_merchant machinist mining_foreman train_conductor station_master quartermaster construction_worker industrial_engineer railway_guard"
              .split(" ")) {
        var trader = (net.minecraft.world.entity.npc.AbstractVillager) Links.mob(job, l);
        require(
            trader.getOffers().size() == 6
                && trader.getOffers().stream()
                    .noneMatch(o -> o.getResult().isEmpty() || o.getCostA().isEmpty()),
            "broken trades " + job);
      }
      if (!has("industry")) {
        var at = find(l, "ironforge_city", 15);
        require(l.getBlockState(at.offset(0, 1, 13)).is(Blocks.LADDER), "gallery ladder");
      }
    }
    if (has("exploration") && !has("industry")) {
      var at = find(l, "abyss_vault", 0);
      require(l.getBlockState(at.south(3).atY(-1950)).is(Blocks.LADDER), "vault ladder");
    }
    for (var id :
        List.of("foreman_pick", "sovereign_plate", "horizontal_borer", "gearbox_upgrade")) {
      boolean active =
          has(
              id.equals("foreman_pick") || id.equals("sovereign_plate")
                  ? "exploration"
                  : "industry");
      var matches =
          l.getRecipeManager().getRecipes().stream()
              .filter(
                  r ->
                      r.value().getResultItem(l.registryAccess()).is(Links.item(id))
                          && r.id().getNamespace().equals("descent"))
              .toList();
      if (active)
        require(matches.size() == 1 && !matches.getFirst().value().isIncomplete(), "recipe " + id);
    }
    System.out.println("PROBE modules " + selected + " entities " + entities);
  }

  private static BlockPos find(ServerLevel l, String name, int dy) {
    var id = Links.key(name);
    var type = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
    var rule =
        (RandomSpreadStructurePlacement)
            l.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id).placement();
    for (int i = 0; i < 10; i++) {
      var cp = rule.getPotentialStructureChunk(l.getSeed(), rule.spacing() * i, 0);
      var start =
          l.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(type);
      if (start != null && start.isValid()) {
        var b = start.getBoundingBox();
        return b.getCenter().atY(b.minY() + dy);
      }
    }
    throw new AssertionError(name);
  }
}
