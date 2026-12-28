package descent.inhabitants;

import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.maps.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;

public final class Guild {
  public static final List<String> JOBS =
      List.of(
          "miner",
          "engineer",
          "blacksmith",
          "cartographer",
          "settlement_guard",
          "deep_merchant",
          "machinist",
          "mining_foreman",
          "train_conductor",
          "station_master",
          "quartermaster",
          "construction_worker",
          "industrial_engineer",
          "railway_guard");
  static final Map<String, DeferredHolder<EntityType<?>, EntityType<Citizen>>> PEOPLE =
      new LinkedHashMap<>();
  static final List<DeferredBlock<Block>> LAMPS = new ArrayList<>();
  static boolean create;

  static void register(
      IEventBus bus, DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    create = ModList.get().isLoaded("create") && ModList.get().isLoaded("descent_industry");
    for (String id : JOBS) {
      var type =
          InhabitantsMod.ENTITIES.register(
              id,
              () ->
                  EntityType.Builder.<Citizen>of(Citizen::new, MobCategory.CREATURE)
                      .sized(.65f, 1.9f)
                      .fireImmune()
                      .build("descent:" + id));
      PEOPLE.put(id, type);
      items.register(
          id + "_spawn_egg",
          () -> new DeferredSpawnEggItem(type, 0xffffff, 0xffffff, new Item.Properties()));
    }
    for (var city : Settlement.NAMES) {
      var lamp =
          blocks.registerSimpleBlock(
              city + "_lantern",
              net.minecraft.world.level.block.state.BlockBehaviour.Properties.ofFullCopy(
                      Blocks.SEA_LANTERN)
                  .lightLevel(s -> 15));
      items.registerSimpleBlockItem(lamp);
      LAMPS.add(lamp);
    }
    items.register("survey_chart", () -> new Chart(new Item.Properties().stacksTo(1)));
    bus.addListener(Guild::attributes);
  }

  static void attributes(EntityAttributeCreationEvent e) {
    PEOPLE.forEach(
        (id, t) ->
            e.put(
                t.get(),
                Villager.createAttributes()
                    .add(Attributes.MAX_HEALTH, id.endsWith("guard") ? 58 : 30)
                    .add(Attributes.ATTACK_DAMAGE, 7)
                    .add(Attributes.MOVEMENT_SPEED, .29)
                    .add(Attributes.FOLLOW_RANGE, 18)
                    .build()));
  }

  public static EntityType<Citizen> person(int i) {
    return PEOPLE.get(JOBS.get(i)).get();
  }

  static Item item(String key) {
    var item = Links.item(key);
    if (item != Items.AIR) return item;
    return switch (key) {
      case "deepsteel_ingot", "machine_plate" -> Items.IRON_INGOT;
      case "lift_station", "shaft_brace", "roller_belt" -> Items.SCAFFOLDING;
      case "lift_panel", "landing_gate", "waybill" -> Items.IRON_TRAPDOOR;
      case "freight_dock", "workshop" -> Items.BARREL;
      case "drill_rig", "tunnel_borer" -> Items.DIAMOND_PICKAXE;
      case "ore_scanner" -> Items.COMPASS;
      default -> throw new IllegalArgumentException("Unknown trade " + key);
    };
  }

  static String id(Mob mob) {
    return BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
  }

  static class Chart extends Item {
    Chart(Properties p) {
      super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
        Level level, Player player, InteractionHand hand) {
      var stack = player.getItemInHand(hand);
      if (!(level instanceof ServerLevel l)) return InteractionResultHolder.success(stack);
      int i = 0;
      while (i < 5 && player.getBlockY() <= (Depth.hadal(l) && i == 4 ? -1790 : Settlement.TOP[i]))
        i++;
      if (player.isShiftKeyDown()) i = Math.max(0, i - 1);
      if (ModList.get().isLoaded("descent_exploration")
          && player.getBlockY() <= (Depth.hadal(l) ? -1890 : -1850)
          && !player.isShiftKeyDown()) i = 6;
      var dest = Settlement.locate(l, player.blockPosition(), i);
      if (dest == null) {
        player.displayClientMessage(Component.translatable("descent.chart.none"), true);
        player.getCooldowns().addCooldown(this, 100);
        return InteractionResultHolder.fail(stack);
      }
      var map = MapItem.create(l, dest.getX(), dest.getZ(), (byte) 2, true, true);
      MapItemSavedData.addTargetDecoration(map, dest, "+", MapDecorationTypes.TARGET_X);
      map.set(
          net.minecraft.core.component.DataComponents.CUSTOM_NAME,
          Component.translatable("descent.city." + i).append("  " + dest.toShortString()));
      return InteractionResultHolder.consume(map);
    }
  }

  private Guild() {}
}
