package descent;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
  public static final List<String> FOES =
      List.of(
          "hollowed",
          "ironbound_raider",
          "ashen_legion",
          "iron_sovereign",
          "tunnel_crawler",
          "scrap_golem",
          "rail_stalker",
          "iron_colossus");
  static final Map<String, DeferredHolder<EntityType<?>, EntityType<Citizen>>> PEOPLE =
      new LinkedHashMap<>();
  static final Map<String, DeferredHolder<EntityType<?>, EntityType<Invader>>> ENEMIES =
      new LinkedHashMap<>();
  static final List<DeferredBlock<Block>> LAMPS = new ArrayList<>();
  static boolean create;

  static void register(
      IEventBus bus, DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    create = ModList.get().isLoaded("create");
    for (String id : JOBS) {
      var type =
          Descent.ENTITIES.register(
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
    for (String id : FOES) {
      boolean boss = id.equals("iron_sovereign") || id.equals("iron_colossus");
      var type =
          Descent.ENTITIES.register(
              id,
              () ->
                  EntityType.Builder.<Invader>of(Invader::new, MobCategory.MONSTER)
                      .sized(boss ? 1f : .68f, id.equals("tunnel_crawler") ? .95f : 1.96f)
                      .fireImmune()
                      .build("descent:" + id));
      ENEMIES.put(id, type);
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
    items.registerSimpleItem(
        "sovereign_core", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    items.registerSimpleItem("machine_plate", new Item.Properties().fireResistant());
    items.register(
        "drill_lance",
        () ->
            new SwordItem(
                Tiers.NETHERITE,
                new Item.Properties()
                    .fireResistant()
                    .attributes(SwordItem.createAttributes(Tiers.NETHERITE, 6, -2.8f))) {
              @Override
              public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity wielder) {
                if (!target.level().isClientSide)
                  target.addEffect(
                      new net.minecraft.world.effect.MobEffectInstance(
                          net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 55, 2),
                      wielder);
                return super.hurtEnemy(stack, target, wielder);
              }
            });
    var materials = DeferredRegister.create(Registries.ARMOR_MATERIAL, "descent");
    var metal =
        materials.register(
            "sovereign",
            () ->
                new ArmorMaterial(
                    Map.of(ArmorItem.Type.CHESTPLATE, 9),
                    14,
                    SoundEvents.ARMOR_EQUIP_NETHERITE,
                    () -> net.minecraft.world.item.crafting.Ingredient.of(item("machine_plate")),
                    List.of(new ArmorMaterial.Layer(ResourceLocation.parse("descent:sovereign"))),
                    3,
                    .18f));
    materials.register(bus);
    items.register(
        "sovereign_plate",
        () ->
            new ArmorItem(
                metal,
                ArmorItem.Type.CHESTPLATE,
                new Item.Properties().durability(880).fireResistant().rarity(Rarity.EPIC)));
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
    ENEMIES.forEach(
        (id, t) -> {
          int i = FOES.indexOf(id);
          boolean boss = i == 3 || i == 7;
          e.put(
              t.get(),
              Monster.createMonsterAttributes()
                  .add(Attributes.SCALE, i == 7 ? 2.1 : boss ? 1.65 : 1)
                  .add(Attributes.MAX_HEALTH, i == 7 ? 360 : boss ? 270 : 24 + i * 6)
                  .add(Attributes.ATTACK_DAMAGE, boss ? 10 : 4 + i % 4)
                  .add(Attributes.ARMOR, boss ? 16 : i * 3)
                  .add(Attributes.MOVEMENT_SPEED, i == 6 ? .34 : i == 5 ? .17 : boss ? .21 : .255)
                  .add(Attributes.KNOCKBACK_RESISTANCE, boss ? .9 : .1)
                  .build());
        });
  }

  public static EntityType<Citizen> person(int i) {
    return PEOPLE.get(JOBS.get(i)).get();
  }

  public static EntityType<Invader> foe(int i) {
    return ENEMIES.get(FOES.get(i)).get();
  }

  static Item item(String key) {
    return BuiltInRegistries.ITEM.get(
        ResourceLocation.parse(key.contains(":") ? key : "descent:" + key));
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
      while (i < 5 && player.getBlockY() <= Settlement.TOP[i]) i++;
      if (player.isShiftKeyDown()) i = Math.max(0, i - 1);
      if (player.getBlockY() <= -1850 && !player.isShiftKeyDown()) i = 6;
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
