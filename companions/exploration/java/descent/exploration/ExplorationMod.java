package descent.exploration;

import descent.*;
import descent.api.Links;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;

@Mod("descent_exploration")
public final class ExplorationMod {
  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("descent");
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("descent");
  static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, "descent");
  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "descent");

  public ExplorationMod(IEventBus bus) {
    Vault.register(bus, BLOCKS, ITEMS);
    ExpeditionGear.register(ITEMS);
    FieldGuide.register(ITEMS, ATTACHMENTS);
    Journal.register(ATTACHMENTS);
    ATTACHMENTS.register(bus);
    Links.log =
        new Links.Log() {
          public net.minecraft.nbt.CompoundTag read(ServerPlayer p) {
            return Journal.read(p);
          }

          public void sync(ServerPlayer p) {
            Journal.sync(p);
          }

          public void note(ServerPlayer p, String key) {
            Journal.note(p, key);
          }
        };
    NeoForge.EVENT_BUS.addListener(
        (PlayerTickEvent.Post e) -> {
          if (e.getEntity() instanceof ServerPlayer p) {
            FieldGuide.retry(p);
            Journal.track(p);
          }
        });
    bus.addListener(ExplorationMod::food);
    armor(bus, ITEMS);
    ENTITIES.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
  }

  private static void food(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent e) {
    mineral(e, "verdite", MobEffects.NIGHT_VISION, 120, 1);
    mineral(e, "violet_opal", MobEffects.DIG_SPEED, 75, 2);
    mineral(e, "rime", MobEffects.FIRE_RESISTANCE, 90, 1);
    mineral(e, "bloodstone", MobEffects.DAMAGE_BOOST, 45, 1);
    mineral(e, "ghostglass", MobEffects.DAMAGE_RESISTANCE, 45, 1);
    mineral(e, "sunheart", MobEffects.REGENERATION, 12, 2);
    mineral(e, "echo_opal", MobEffects.DAMAGE_RESISTANCE, 30, 2);
  }

  private static void mineral(
      net.neoforged.neoforge.event.ModifyDefaultComponentsEvent e,
      String id,
      Holder<MobEffect> effect,
      int seconds,
      int level) {
    e.modify(
        Links.item(id + "_shard"),
        b ->
            b.set(
                net.minecraft.core.component.DataComponents.FOOD,
                new FoodProperties.Builder()
                    .alwaysEdible()
                    .effect(() -> new MobEffectInstance(effect, 20 * seconds, level - 1), 1f)
                    .build()));
  }

  static void armor(IEventBus bus, DeferredRegister.Items items) {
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
                    () ->
                        net.minecraft.world.item.crafting.Ingredient.of(
                            Links.item("machine_plate") == Items.AIR
                                ? Items.IRON_INGOT
                                : Links.item("machine_plate")),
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
  }
}
