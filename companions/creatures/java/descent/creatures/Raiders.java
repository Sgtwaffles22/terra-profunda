package descent.creatures;

import descent.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.saveddata.maps.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;

public final class Raiders {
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
  static final Map<String, DeferredHolder<EntityType<?>, EntityType<Invader>>> ENEMIES =
      new LinkedHashMap<>();

  static void register(IEventBus bus, DeferredRegister.Items items) {
    for (String id : FOES) {
      boolean boss = id.equals("iron_sovereign") || id.equals("iron_colossus");
      var type =
          CreaturesMod.ENTITIES.register(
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
    items.registerSimpleItem(
        "sovereign_core", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    items.registerSimpleItem("machine_plate", new Item.Properties().fireResistant());
    bus.addListener(Raiders::attributes);
  }

  static void attributes(EntityAttributeCreationEvent e) {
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
}
