package testmod;

import static net.minecraft.world.InteractionHand.*;
import static testmod.GearProbe.*;
import static testmod.Probe.require;

import descent.gear.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.*;

final class PlayProbe {
  static void refresh(ServerPlayer p) {
    ((probe.GearAccess) p).probe$equipment();
  }

  static void anvil(ServerLevel l) {
    var p = player(l);
    int n = 0;
    for (String name : Equipment.names()) {
      var stack = stack(name);
      if (!stack.isDamageableItem()) continue;
      String part =
          name.startsWith("verdite_") || name.equals("belay_reel")
              ? "verdite_plate"
              : name.startsWith("rimeguard_") || name.equals("rift_pike")
                  ? "rime_plate"
                  : name.equals("ghostglass_visor") ? "ghostglass_lens" : "abyssal_core";
      var menu = new AnvilMenu(1, p.getInventory());
      stack.setDamageValue(stack.getMaxDamage() - 1);
      menu.getSlot(0).set(stack);
      menu.getSlot(1).set(stack(part));
      var out = menu.getSlot(2).getItem();
      require(
          out.is(stack.getItem()) && out.getDamageValue() < stack.getDamageValue(),
          "anvil " + name + " " + out);
      n++;
    }
    require(n == 31, "repair count " + n);
    System.out.println("PROBE 31 real anvil repairs");
  }

  static void armor(ServerLevel l) {
    var source = l.damageSources().mobAttack(new Zombie(l));
    for (int ench : new int[] {0, 4}) {
      var nether = player(l);
      var abyss = player(l);
      for (var k : List.of("helmet", "chestplate", "leggings", "boots")) {
        var a = new ItemStack(mc("netherite_" + k));
        var b = stack("abyssal_" + k);
        var slot = ((ArmorItem) a.getItem()).getEquipmentSlot();
        if (ench > 0) {
          var prot =
              l.registryAccess()
                  .registryOrThrow(Registries.ENCHANTMENT)
                  .getHolderOrThrow(Enchantments.PROTECTION);
          a.enchant(prot, ench);
          b.enchant(prot, ench);
        }
        nether.setItemSlot(slot, a);
        abyss.setItemSlot(slot, b);
      }
      refresh(nether);
      refresh(abyss);
      require(
          nether.getArmorValue() == 20
              && abyss.getArmorValue() == 22
              && abyss.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 16,
          "armour totals");
      var values = new ArrayList<String>();
      for (float raw : new float[] {1, 8, 20, 40, 80}) {
        float net = nether.afterArmor(source, raw), deep = abyss.afterArmor(source, raw);
        require(net > 0 && deep > 0 && deep < net, "balance " + net + " " + deep);
        values.add(String.format(Locale.ROOT, "%.2f/%.2f", net, deep));
      }
      System.out.println(
          "PROBE Netherite/Abyssal after 1 8 20 40 80 damage, protection " + ench + " " + values);
    }
  }

  static void reach(ServerLevel l) {
    var p = player(l);
    p.setItemInHand(MAIN_HAND, stack("rift_pike"));
    refresh(p);
    for (int i = 9; i <= 13; i++) ToolProbe.put(l, new BlockPos(8, 202, i), Blocks.AIR);
    var z = new Zombie(l);
    z.setPos(8.5, 201, 12.45);
    require(
        p.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) == 4
            && p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE) == 4.5,
        "interaction ranges");
    require(!NeoForge.EVENT_BUS.post(new AttackEntityEvent(p, z)).isCanceled(), "pike valid");
    var obstruction = new BlockPos(8, 202, 10);
    ToolProbe.put(l, obstruction, Blocks.STONE);
    require(NeoForge.EVENT_BUS.post(new AttackEntityEvent(p, z)).isCanceled(), "through wall");
    ToolProbe.put(l, obstruction, Blocks.AIR);
    z.setPos(8.5, 201, 14);
    require(NeoForge.EVENT_BUS.post(new AttackEntityEvent(p, z)).isCanceled(), "out of range");
    System.out.println(
        "PROBE pike extended entity reach, ordinary block reach, solid wall and distance limits");
  }

  static void caches(ServerLevel l) {
    var p = player(l);
    var at = new BlockPos(9, 201, 9);
    var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false);
    for (var key : Equipment.RELICS) {
      ToolProbe.put(l, at, Equipment.cache(key));
      var state = l.getBlockState(at);
      p.setItemInHand(MAIN_HAND, new ItemStack(Items.PAPER));
      require(!state.useWithoutItem(l, p, hit).consumesAction(), "use with item");
      p.setItemInHand(MAIN_HAND, ItemStack.EMPTY);
      ToolProbe.protect = at;
      require(
          !state.useWithoutItem(l, p, hit).consumesAction()
              && l.getBlockState(at).is(Equipment.cache(key)),
          "protected cache");
      ToolProbe.protect = null;
      require(
          state.useWithoutItem(l, p, hit).consumesAction() && l.isEmptyBlock(at), "open " + key);
      require(!state.useWithoutItem(l, p, hit).consumesAction(), "duplicate open");
      var drops =
          l.getEntitiesOfClass(
              ItemEntity.class,
              new AABB(at).inflate(.99),
              e ->
                  e.getItem().is(Equipment.item(key))
                      || e.getItem().is(Equipment.item(key + "_pattern")));
      require(
          drops.size() == 2 && drops.get(0).getItem().getItem() != drops.get(1).getItem().getItem(),
          "cache loot " + key + " " + drops);
      for (var e : drops) e.discard();
    }
    System.out.println(
        "PROBE 4 grounded cache interactions, cancellation, single award and no duplicates");
  }

  static void anchors(ServerLevel l) {
    var a = new BlockPos(5, 241, 9);
    ToolProbe.put(l, a, Blocks.STONE);
    for (int i = 0; i < 4; i++) {
      var p = player(l);
      p.setPos(5.5, 240, 2.5);
      p.setXRot(0);
      p.setYRot(0);
      p.setYHeadRot(0);
      p.setItemInHand(MAIN_HAND, new ItemStack(Items.STRING));
      var reel = stack("belay_reel");
      p.setItemInHand(OFF_HAND, reel);
      require(
          reel.getItem().use(l, p, OFF_HAND).getResult().consumesAction()
              && p.getMainHandItem().isEmpty(),
          "offhand anchor");
      switch (i) {
        case 0 ->
            NeoForge.EVENT_BUS.post(
                new PlayerEvent.PlayerChangedDimensionEvent(p, Level.OVERWORLD, Level.NETHER));
        case 1 -> NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
        case 2 -> NeoForge.EVENT_BUS.post(new LivingDeathEvent(p, l.damageSources().fall()));
        default -> {
          p.setItemInHand(OFF_HAND, ItemStack.EMPTY);
          reel.getItem().onUseTick(l, p, reel, 71999);
        }
      }
      require(BelayReel.line(p) == null, "lingering attachment " + i);
    }
    System.out.println("PROBE offhand reel detach on dimension, logout, death, item swap");
  }

  static void run(ServerLevel l) {
    anvil(l);
    armor(l);
    reach(l);
    caches(l);
    anchors(l);
  }
}
