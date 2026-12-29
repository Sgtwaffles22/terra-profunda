package descent.gear;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.registries.*;

/** Gear identifiers and material values are shared by the server and the optional client code. */
public final class Equipment {
  private Equipment() {}

  public static ResourceLocation id(String path) {
    return ResourceLocation.fromNamespaceAndPath("descent", path);
  }

  public enum Family {
    VERDITE("verdite_plate", 17, 4, 24, 780, 7, 2, 14),
    RIMEGUARD("rime_plate", 20, 10, 35, 1792, 8.5f, 3.5f, 12),
    ABYSSAL("abyssal_core", 22, 16, 46, 2560, 10, 5, 15);
    public final String key, component;
    public final int total, armorLife, uses, enchantability;
    public final float toughness, speed, attack;
    private Holder<ArmorMaterial> armor;
    private Tier tools;

    Family(
        String part,
        int total,
        float t,
        int life,
        int uses,
        float speed,
        float attack,
        int enchantability) {
      this.key = name().toLowerCase(Locale.ROOT);
      this.component = part;
      this.total = total;
      toughness = t;
      armorLife = life;
      this.uses = uses;
      this.speed = speed;
      this.attack = attack;
      this.enchantability = enchantability;
    }

    public boolean fireproof() {
      return this == ABYSSAL;
    }

    public int protection(ArmorItem.Type type) {
      return switch (type) {
        case HELMET, BOOTS -> this == VERDITE ? 2 : 3;
        case CHESTPLATE -> this == VERDITE ? 7 : this == RIMEGUARD ? 8 : 9;
        case LEGGINGS -> this == ABYSSAL ? 7 : 6;
        case BODY -> total / 2;
      };
    }

    ArmorMaterial material() {
      var map = new EnumMap<ArmorItem.Type, Integer>(ArmorItem.Type.class);
      for (var type : ArmorItem.Type.values()) map.put(type, protection(type));
      return new ArmorMaterial(
          map,
          enchantability,
          switch (this) {
            case VERDITE -> SoundEvents.ARMOR_EQUIP_IRON;
            case RIMEGUARD -> SoundEvents.ARMOR_EQUIP_DIAMOND;
            case ABYSSAL -> SoundEvents.ARMOR_EQUIP_NETHERITE;
          },
          repair(component),
          List.of(new ArmorMaterial.Layer(id(key))),
          toughness / 4,
          fireproof() ? .1f : 0f);
    }

    Item.Properties props() {
      var p = new Item.Properties();
      if (fireproof()) p.fireResistant().rarity(Rarity.RARE);
      return p;
    }

    Item make(String kind) {
      Tier t = tools;
      var p = props();
      return switch (kind) {
        case "sword" -> new SwordItem(t, p.attributes(SwordItem.createAttributes(t, 3, -2.4f)));
        case "pickaxe" ->
            new PickaxeItem(t, p.attributes(DiggerItem.createAttributes(t, 1, -2.8f)));
        case "shovel" -> new ShovelItem(t, p.attributes(DiggerItem.createAttributes(t, 1.5f, -3f)));
        case "axe" ->
            new AxeItem(
                t,
                p.attributes(
                    DiggerItem.createAttributes(
                        t, this == VERDITE ? 6 : 5, this == VERDITE ? -3.1f : -3)));
        case "hoe" ->
            new HoeItem(
                t, p.attributes(DiggerItem.createAttributes(t, -attack, this == VERDITE ? -1 : 0)));
        default -> {
          var type = ArmorItem.Type.valueOf(kind.toUpperCase(Locale.ROOT));
          yield new Suit(this, type, p.durability(type.getDurability(armorLife)));
        }
      };
    }
  }

  public static final class Suit extends ArmorItem {
    public final Family family;

    Suit(Family f, ArmorItem.Type type, Item.Properties p) {
      super(f.armor, type, p);
      family = f;
    }
  }

  public static final List<String> PIECES =
      List.of(
          "helmet", "chestplate", "leggings", "boots", "sword", "pickaxe", "axe", "shovel", "hoe");
  public static final List<String> RELICS =
      List.of("belay_reel", "rift_pike", "ghostglass_visor", "seam_hammer");
  public static final List<String> PARTS =
      List.of(
          "inlay_pattern",
          "echo_pattern",
          "verdite_plate",
          "rime_plate",
          "abyssal_core",
          "ghostglass_lens");
  private static final Map<String, DeferredItem<? extends Item>> GEAR = new LinkedHashMap<>();
  private static final Map<String, DeferredBlock<? extends Block>> CACHES = new LinkedHashMap<>();

  public static Set<String> names() {
    return Collections.unmodifiableSet(GEAR.keySet());
  }

  public static Item item(String name) {
    return GEAR.get(name).get();
  }

  public static Block cache(String relic) {
    return CACHES.get(relic).get();
  }

  private static Supplier<Ingredient> repair(String name) {
    return () -> Ingredient.of(item(name));
  }

  private static final DeferredRegister<ArmorMaterial> ARMOR =
      DeferredRegister.create(Registries.ARMOR_MATERIAL, "descent");
  private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
      DeferredRegister.create(Registries.RECIPE_SERIALIZER, "descent");
  static final DeferredHolder<RecipeSerializer<?>, GearSmithing.Serializer> SMITH =
      RECIPES.register("equipment_upgrade", GearSmithing.Serializer::new);

  private static void add(DeferredRegister.Items items, String name, Supplier<Item> factory) {
    GEAR.put(name, items.register(name, factory));
  }

  public static void register(
      IEventBus bus, DeferredRegister.Items items, DeferredRegister.Blocks blocks) {
    for (var f : Family.values()) {
      f.armor = ARMOR.register(f.key, f::material);
      f.tools =
          new SimpleTier(
              switch (f) {
                case VERDITE -> BlockTags.INCORRECT_FOR_IRON_TOOL;
                case RIMEGUARD -> BlockTags.INCORRECT_FOR_DIAMOND_TOOL;
                case ABYSSAL -> BlockTags.INCORRECT_FOR_NETHERITE_TOOL;
              },
              f.uses,
              f.speed,
              f.attack,
              f.enchantability,
              repair(f.component));
      for (var kind : PIECES) add(items, f.key + "_" + kind, () -> f.make(kind));
    }
    var visor =
        ARMOR.register(
            "ghostglass",
            () ->
                new ArmorMaterial(
                    Map.of(ArmorItem.Type.HELMET, 3),
                    14,
                    SoundEvents.ARMOR_EQUIP_DIAMOND,
                    repair("ghostglass_lens"),
                    List.of(new ArmorMaterial.Layer(id("ghostglass"))),
                    3,
                    0));
    add(items, "belay_reel", BelayReel::new);
    add(items, "rift_pike", Pike::new);
    add(items, "ghostglass_visor", () -> new Instruments.Visor(visor));
    add(items, "seam_hammer", Hammer::new);
    add(items, "depth_gauge", Instruments.Gauge::new);
    for (String part : PARTS)
      add(
          items,
          part,
          () ->
              switch (part) {
                case "inlay_pattern" -> new Instruments.Pattern();
                case "echo_pattern", "abyssal_core" ->
                    new Item(new Item.Properties().fireResistant().rarity(Rarity.RARE));
                default -> new Item(new Item.Properties());
              });
    for (String relic : RELICS) {
      add(items, relic + "_pattern", () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
      CACHES.put(
          relic,
          blocks.register(
              relic + "_cache",
              () ->
                  new Reliquary(
                      BlockBehaviour.Properties.of()
                          .mapColor(MapColor.COLOR_GRAY)
                          .strength(.8f, 1200)
                          .sound(SoundType.COPPER)
                          .lightLevel(s -> 9)
                          .noOcclusion())));
    }
    ARMOR.register(bus);
    RECIPES.register(bus);
    Abilities.register(bus);
  }

  public static final class Hammer extends PickaxeItem {
    Hammer() {
      this(
          new SimpleTier(
              BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 1024, 9, 4, 15, repair("abyssal_core")));
    }

    private Hammer(Tier t) {
      super(
          t,
          new Properties()
              .rarity(Rarity.EPIC)
              .fireResistant()
              .attributes(DiggerItem.createAttributes(t, 2, -3.2f)));
    }
  }

  public static final class Pike extends SwordItem {
    Pike() {
      this(
          new SimpleTier(
              BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 1792, 8, 3, 12, repair("rime_plate")));
    }

    private Pike(Tier t) {
      super(
          t,
          new Properties()
              .rarity(Rarity.RARE)
              .attributes(
                  SwordItem.createAttributes(t, 3, -2.9f)
                      .withModifierAdded(
                          Attributes.ENTITY_INTERACTION_RANGE,
                          new AttributeModifier(
                              id("rift_pike_reach"), 1, AttributeModifier.Operation.ADD_VALUE),
                          EquipmentSlotGroup.MAINHAND)));
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
      return !enchantment.is(Enchantments.SWEEPING_EDGE)
          && super.isPrimaryItemFor(stack, enchantment);
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
      return !enchantment.is(Enchantments.SWEEPING_EDGE)
          && super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility action) {
      return action != ItemAbilities.SWORD_SWEEP && super.canPerformAction(stack, action);
    }
  }
}
