package testmod;

import static descent.gear.Equipment.*;
import static testmod.Probe.require;

import com.mojang.authlib.GameProfile;
import descent.*;
import descent.gear.*;
import io.netty.buffer.Unpooled;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.armortrim.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.common.util.FakePlayer;

final class GearProbe {
  static final class Explorer extends FakePlayer {
    Explorer(ServerLevel level) {
      super(level, new GameProfile(UUID.randomUUID(), "Explorer"));
    }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
      return false;
    }

    float afterArmor(DamageSource source, float raw) {
      damageContainers.push(
          new net.neoforged.neoforge.common.damagesource.DamageContainer(source, raw));
      try {
        return getDamageAfterMagicAbsorb(source, getDamageAfterArmorAbsorb(source, raw));
      } finally {
        damageContainers.pop();
      }
    }

    @Override
    public boolean isFakePlayer() {
      return false;
    }
  }

  static Explorer player(ServerLevel l) {
    var p = new Explorer(l);
    if (p.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) p.setGameMode(GameType.SURVIVAL);
    p.getAbilities().mayBuild = true;
    p.getAbilities().instabuild = false;
    p.setPos(8.5, 201, 8.5);
    return p;
  }

  static ItemStack stack(String n) {
    return new ItemStack(Equipment.item(n));
  }

  static Item mc(String key) {
    return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(key));
  }

  static ItemStack craft(ServerLevel l, String result, int count, Item... ingredients) {
    List<ItemStack> slots = new ArrayList<>();
    for (var item : ingredients) slots.add(new ItemStack(item));
    while (slots.size() < 9) slots.add(ItemStack.EMPTY);
    var input = CraftingInput.of(3, 3, slots);
    var recipe =
        l.getRecipeManager()
            .getRecipeFor(RecipeType.CRAFTING, input, l)
            .orElseThrow(() -> new AssertionError("missing " + result));
    var made = recipe.value().assemble(input, l.registryAccess());
    require(
        made.is(item(result)) && made.getCount() == count,
        result + " count/recipe mismatch " + made);
    return made;
  }

  static ItemStack smith(ServerLevel l, Item pattern, Item base, Item ingredient, Item target) {
    var before = new ItemStack(base);
    var access = l.registryAccess();
    var ench = access.registryOrThrow(Registries.ENCHANTMENT);
    var mending = ench.getHolderOrThrow(Enchantments.MENDING);
    var unbreaking = ench.getHolderOrThrow(Enchantments.UNBREAKING);
    var curse = ench.getHolderOrThrow(Enchantments.VANISHING_CURSE);
    var sweep = ench.getHolderOrThrow(Enchantments.SWEEPING_EDGE);
    var lure = ench.getHolderOrThrow(Enchantments.LURE);
    if (target instanceof Equipment.Pike) before.enchant(sweep, 3);
    if (target instanceof BelayReel) before.enchant(lure, 3);
    before.enchant(mending, 1);
    before.enchant(unbreaking, 3);
    before.enchant(curse, 1);
    before.set(DataComponents.CUSTOM_NAME, Component.literal("Through the fault"));
    before.set(DataComponents.REPAIR_COST, 7);
    if (base instanceof ArmorItem) {
      var trim =
          new ArmorTrim(
              access
                  .registryOrThrow(Registries.TRIM_MATERIAL)
                  .getHolderOrThrow(TrimMaterials.QUARTZ),
              access
                  .registryOrThrow(Registries.TRIM_PATTERN)
                  .getHolderOrThrow(TrimPatterns.SENTRY));
      before.set(DataComponents.TRIM, trim);
    }
    var in = new SmithingRecipeInput(new ItemStack(pattern), before, new ItemStack(ingredient));
    var menu = new net.minecraft.world.inventory.SmithingMenu(1, player(l).getInventory());
    for (int i = 0; i < 3; i++) {
      var slot = menu.getSlot(i);
      require(slot.mayPlace(in.getItem(i)), "smithing slot " + i + " for " + target);
      slot.set(in.getItem(i).copy());
    }
    require(menu.getSlot(3).getItem().is(target), "missing smithing table output " + target);
    var entry =
        l.getRecipeManager()
            .getRecipeFor(RecipeType.SMITHING, in, l)
            .orElseThrow(() -> new AssertionError("smithing " + target));
    require(entry.value() instanceof GearSmithing, "unexpected recipe " + entry.id());
    var ser = (GearSmithing.Serializer) entry.value().getSerializer();
    var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
    GearSmithing decoded;
    try {
      ser.streamCodec().encode(buffer, (GearSmithing) entry.value());
      decoded = ser.streamCodec().decode(buffer);
      require(buffer.readableBytes() == 0 && decoded.matches(in, l), "smithing network " + target);
    } finally {
      buffer.release();
    }
    ItemStack output = ItemStack.EMPTY;
    for (int wear : new int[] {0, 1, before.getMaxDamage() - 1, before.getMaxDamage() / 3}) {
      before.setDamageValue(wear);
      output = entry.value().assemble(in, access);
      if (target instanceof Equipment.Pike)
        require(
            !output.supportsEnchantment(sweep) && output.getEnchantments().getLevel(sweep) == 0,
            "pike accepts sweep");
      if (target instanceof BelayReel)
        require(
            !output.supportsEnchantment(lure) && output.getEnchantments().getLevel(lure) == 0,
            "reel accepts fishing enchant");
      int expected =
          Math.min(
              output.getMaxDamage() - 1,
              Math.ceilDiv(wear * output.getMaxDamage(), before.getMaxDamage()));
      require(
          output.getDamageValue() == expected
              && before.getDamageValue() == wear
              && output.is(target)
              && output.getCount() == 1,
          "wear " + target);
      require(
          ItemStack.matches(output, decoded.assemble(in, access)), "network mismatch " + target);
      require(
          output.getHoverName().getString().equals("Through the fault")
              && output.get(DataComponents.REPAIR_COST) == 7,
          "name/cost " + target);
      require(
          output.getEnchantmentLevel(mending) == 1
              && output.getEnchantmentLevel(unbreaking) == 3
              && output.getEnchantmentLevel(curse) == 1,
          "enchantments " + target);
      require(
          Objects.equals(output.get(DataComponents.TRIM), before.get(DataComponents.TRIM)),
          "trim " + target);
    }
    require(target.isValidRepairItem(output, new ItemStack(ingredient)), "repair " + target);
    require(
        !target.isValidRepairItem(output, new ItemStack(Items.DIRT)),
        "repairs with dirt " + target);
    return output;
  }

  static double modifier(ItemStack stack, Holder<Attribute> what) {
    double[] value = {0};
    stack.forEachModifier(
        EquipmentSlot.MAINHAND,
        (attr, mod) -> {
          if (attr.equals(what)) value[0] += mod.amount();
        });
    return value[0];
  }

  static void recipes(ServerLevel l) {
    craft(l, "inlay_pattern", 4, Items.PAPER, Items.COPPER_INGOT, Items.REDSTONE);
    craft(
        l,
        "depth_gauge",
        1,
        Items.IRON_INGOT,
        Items.IRON_INGOT,
        Items.STRING,
        Items.STRING,
        Items.REDSTONE);
    Item v = mcShard("verdite"),
        r = mcShard("rime"),
        o = mcShard("violet_opal"),
        g = mcShard("ghostglass"),
        e = mcShard("echo_opal");
    craft(l, "verdite_plate", 1, v, Items.COPPER_INGOT, v, v);
    craft(l, "rime_plate", 1, r, r, Items.GOLD_INGOT, o, o);
    craft(
        l,
        "abyssal_core",
        1,
        e,
        e,
        e,
        e,
        g,
        mcShard("bloodstone"),
        mcShard("sunheart"),
        Items.OBSIDIAN);
    craft(l, "ghostglass_lens", 1, g, g, g, g);
    int count = 0;
    for (var f : Family.values()) {
      String base = new String[] {"iron", "diamond", "netherite"}[f.ordinal()];
      int protection = 0;
      float toughness = 0;
      for (var key : PIECES) {
        Item target = item(f.key + "_" + key);
        var result =
            smith(
                l,
                item(f == Family.ABYSSAL ? "echo_pattern" : "inlay_pattern"),
                mc(base + "_" + key),
                item(f.component),
                target);
        if (result.getItem() instanceof ArmorItem armor) {
          require(result.is(ItemTags.TRIMMABLE_ARMOR), "missing trim tag");
          require(
              result.getMaxDamage() == armor.getType().getDurability(f.armorLife), "armour life");
          protection += armor.getDefense();
          toughness += armor.getToughness();
        } else {
          require(result.getMaxDamage() == f.uses, "tool life");
          if (key.equals("sword")) {
            double dmg = 1 + modifier(result, Attributes.ATTACK_DAMAGE);
            require(
                dmg == new double[] {6, 7.5, 9}[f.ordinal()]
                    && Math.abs(modifier(result, Attributes.ATTACK_SPEED) + 2.4) < .001,
                "sword stats " + dmg);
          }
          if (key.equals("pickaxe")) {
            require(
                result.getDestroySpeed(Blocks.STONE.defaultBlockState()) == f.speed, "speed " + f);
            require(
                result.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState())
                    == (f != Family.VERDITE),
                "mining " + f);
          }
        }
        count++;
        if (f == Family.RIMEGUARD) {
          smith(
              l,
              Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
              target,
              Items.NETHERITE_INGOT,
              mc("netherite_" + key));
          count++;
        }
      }
      require(protection == f.total && toughness == f.toughness, "defence " + f);
      System.out.println(
          "PROBE family "
              + f
              + " armour "
              + protection
              + " toughness "
              + toughness
              + " tool uses "
              + f.uses);
    }
    for (int i = 0; i < 4; i++) {
      var key = RELICS.get(i);
      var base =
          new Item[] {
                Items.FISHING_ROD,
                Items.DIAMOND_SWORD,
                Items.DIAMOND_HELMET,
                Items.NETHERITE_PICKAXE
              }
              [i];
      var mat = new String[] {"verdite_plate", "rime_plate", "ghostglass_lens", "abyssal_core"}[i];
      var pattern = item(key + "_pattern");
      craft(
          l,
          key + "_pattern",
          2,
          pattern,
          new Item[] {v, r, g, e}[i],
          Items.PAPER,
          Items.COPPER_INGOT);
      smith(l, pattern, base, item(mat), item(key));
      count++;
      for (ItemStack tool : List.of(ItemStack.EMPTY, new ItemStack(Items.DIAMOND_PICKAXE))) {
        if (!tool.isEmpty())
          tool.enchant(
              l.registryAccess()
                  .registryOrThrow(Registries.ENCHANTMENT)
                  .getHolderOrThrow(Enchantments.SILK_TOUCH),
              1);
        var drops =
            Block.getDrops(
                Equipment.cache(key).defaultBlockState(),
                l,
                new BlockPos(0, -300, 0),
                null,
                null,
                tool);
        require(
            drops.size() == 2
                && drops.stream().anyMatch(s -> s.is(item(key)) && s.getCount() == 1)
                && drops.stream().anyMatch(s -> s.is(pattern) && s.getCount() == 1),
            "cache drops " + key + " " + drops);
      }
    }
    var pike = stack("rift_pike");
    require(
        !pike.canPerformAction(ItemAbilities.SWORD_SWEEP)
            && modifier(pike, Attributes.ENTITY_INTERACTION_RANGE) == 1
            && modifier(pike, Attributes.BLOCK_INTERACTION_RANGE) == 0
            && modifier(pike, Attributes.ATTACK_DAMAGE) == 6
            && Math.abs(modifier(pike, Attributes.ATTACK_SPEED) + 2.9) < .001,
        "pike stats");
    require(count == 40 && Equipment.names().size() == 42, "gear registration");
    System.out.println(
        "PROBE 32 gear, 10 materials, 40 smithing including network and wear, 10 crafting, 4 loot"
            + " tables");
  }

  static Item mcShard(String n) {
    return BuiltInRegistries.ITEM.get(id(n + "_shard"));
  }

  static void run(ServerLevel l) throws Exception {
    recipes(l);
    if (!Boolean.getBoolean("descentprobe.longsites")) {
      AbilityProbe.run(l);
      AbilityProbe.instruments(l);
      ToolProbe.hammer(l);
      ToolProbe.reel(l);
      PlayProbe.run(l);
    }
    CacheProbe.safety(l);
    CacheProbe.run(l);
  }
}
