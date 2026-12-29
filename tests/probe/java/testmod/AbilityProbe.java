package testmod;

import static descent.gear.Equipment.*;
import static net.minecraft.world.InteractionHand.*;
import static net.minecraft.world.entity.EquipmentSlot.*;
import static testmod.GearProbe.*;
import static testmod.Probe.require;

import descent.Descent;
import descent.gear.*;
import descent.gear.Instruments;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;

final class AbilityProbe {
  static void suit(ServerPlayer p, String key) {
    for (var s : List.of("helmet", "chestplate", "leggings", "boots")) {
      var piece = stack(key + "_" + s);
      p.setItemSlot(((ArmorItem) piece.getItem()).getEquipmentSlot(), piece);
    }
  }

  static void run(ServerLevel l) {
    var p = player(l);
    suit(p, "verdite");
    require(Abilities.fullSet(p) == Family.VERDITE, "full verdite");
    p.setItemSlot(LEGS, stack("rimeguard_leggings"));
    require(Abilities.fullSet(p) == null, "mixed set");
    suit(p, "verdite");
    Abilities.activate(p);
    require(
        Abilities.remaining(p, "lamp") == 1200
            && p.getEffect(MobEffects.NIGHT_VISION).getDuration() == 400,
        "lamp");
    var save = p.saveWithoutId(new CompoundTag());
    var other = player(l);
    other.load(save);
    require(Abilities.remaining(other, "lamp") == 1200, "login bypass");
    var cloned = player(l);
    cloned.restoreFrom(p, false);
    require(Abilities.remaining(cloned, "lamp") == 1200, "respawn bypass");
    var effect = player(l);
    suit(effect, "verdite");
    effect.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 800, 1));
    Abilities.activate(effect);
    require(
        Abilities.remaining(effect, "lamp") == 0
            && effect.getEffect(MobEffects.NIGHT_VISION).getDuration() == 800,
        "longer effect");
    var source = l.damageSources();
    suit(p, "rimeguard");
    var fire = source.lava();
    p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 30));
    require(Abilities.guard(p, fire, 13) == 13 && Abilities.remaining(p, "shield") == 0, "immune");
    p.removeEffect(MobEffects.FIRE_RESISTANCE);
    require(
        Abilities.guard(p, fire, 13) == 7
            && Abilities.remaining(p, "shield") == 1800
            && p.getEffect(MobEffects.FIRE_RESISTANCE).getDuration() == 120,
        "heat shield");
    p.removeEffect(MobEffects.FIRE_RESISTANCE);
    p.setItemSlot(HEAD, ItemStack.EMPTY);
    suit(p, "rimeguard");
    require(
        Abilities.guard(p, fire, 1) == 1 && Abilities.remaining(p, "shield") == 1800,
        "shield swap");
    var event = player(l);
    suit(event, "rimeguard");
    ((probe.ExplorerAccess) (Object) event).probe$spawnTime(0);
    event.hurt(source.inFire(), 2);
    require(
        event.getHealth() == 20 && event.hasEffect(MobEffects.FIRE_RESISTANCE),
        "real fire hit " + event.getHealth());
    suit(p, "abyssal");
    var zombie = source.mobAttack(new Zombie(l));
    require(Abilities.guard(p, zombie, 11) == 11, "threshold");
    p.setAbsorptionAmount(4);
    if (p.getAbsorptionAmount() > 0) require(Abilities.guard(p, zombie, 12) == 12, "absorbed");
    p.setAbsorptionAmount(0);
    for (var s :
        List.of(
            source.fall(),
            source.fellOutOfWorld(),
            source.drown(),
            source.starve(),
            fire,
            source.playerAttack(other)))
      require(
          Abilities.guard(p, s, 17) == 17 && Abilities.remaining(p, "echo") == 0,
          "illegal Echo Guard " + s);
    require(
        Abilities.guard(p, zombie, 12) == 4
            && Abilities.remaining(p, "echo") == 1800
            && Abilities.guard(p, zombie, 13) == 13,
        "echo");
    p.setItemSlot(HEAD, stack("ghostglass_visor"));
    require(Abilities.fullSet(p) == null, "visor mixed");
    var visor = p.getItemBySlot(HEAD);
    var marker = new BlockPos(6000, 187, 1887);
    int before = l.getChunkSource().getLoadedChunksCount();
    Instruments.mark(visor, l, marker);
    var stored =
        ItemStack.parseOptional(l.registryAccess(), (CompoundTag) visor.save(l.registryAccess()));
    require(
        marker.equals(Instruments.marker(stored, l))
            && Instruments.marker(stored, l.getServer().getLevel(Level.NETHER)) == null,
        "marker");
    var navigator = player(l);
    navigator.setItemSlot(HEAD, stored);
    Abilities.activate(navigator);
    require(l.getChunkSource().getLoadedChunksCount() == before, "marker loaded chunks");
    System.out.println(
        "PROBE bonuses, immunities, hostile limits, cooldown swap/login/respawn, visor save &"
            + " remote reads");
  }

  static void instruments(ServerLevel l) {
    var p = player(l);
    var pos = new BlockPos(8, -2002, 8);
    l.setBlock(pos, Descent.PRISM.get().defaultBlockState(), 2);
    l.setBlock(pos.above(), Descent.PRISM.get().defaultBlockState(), 2);
    p.setPos(8.5, -2000, 8.5);
    p.setItemInHand(MAIN_HAND, new ItemStack(item("inlay_pattern"), 5));
    require(!Instruments.charge(p, MAIN_HAND, pos.above(), Direction.UP), "shallow prism");
    for (int i = 1; i < p.getInventory().items.size(); i++)
      p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
    require(
        !Instruments.charge(p, MAIN_HAND, pos, Direction.UP) && p.getMainHandItem().getCount() == 5,
        "pattern loss");
    p.getInventory().setItem(1, ItemStack.EMPTY);
    require(
        Instruments.charge(p, MAIN_HAND, pos, Direction.UP)
            && p.getMainHandItem().getCount() == 1
            && p.getInventory().getItem(1).is(item("echo_pattern"))
            && p.getInventory().getItem(1).getCount() == 4,
        "first batch");
    require(
        Instruments.charge(p, MAIN_HAND, pos, Direction.UP)
            && p.getMainHandItem().is(item("echo_pattern"))
            && p.getMainHandItem().getCount() == 1
            && l.getBlockState(pos).is(Descent.PRISM.get()),
        "last blank");
    p.setItemInHand(OFF_HAND, new ItemStack(item("inlay_pattern"), 4));
    p.setPos(4, -1988, 4);
    require(!Instruments.charge(p, OFF_HAND, pos, Direction.UP), "out of reach");
    var nether = l.getServer().getLevel(Level.NETHER);
    var visitor = player(nether);
    nether.setBlock(new BlockPos(8, 60, 8), Descent.PRISM.get().defaultBlockState(), 2);
    visitor.setPos(8.5, 61, 8.5);
    visitor.setItemInHand(MAIN_HAND, stack("inlay_pattern"));
    require(
        !Instruments.charge(visitor, MAIN_HAND, new BlockPos(8, 60, 8), Direction.UP),
        "wrong dimension");
    var above = new BlockPos(9, 298, 9);
    for (int i = 1; i <= 256; i++) l.setBlock(above.below(i), Blocks.AIR.defaultBlockState(), 18);
    require(Instruments.read(l, above).kind() == Instruments.Contact.DEEPER, "gauge no ground");
    l.setBlock(above.below(256), Blocks.STONE.defaultBlockState(), 18);
    require(
        Instruments.read(l, above).equals(new Instruments.Reading(Instruments.Contact.SOLID, 256)),
        "gauge at 256");
    l.setBlock(above.below(13), Blocks.WATER.defaultBlockState(), 18);
    require(
        Instruments.read(l, above).equals(new Instruments.Reading(Instruments.Contact.FLUID, 13)),
        "fluid");
    var outside = above.offset(16000, 0, -16000);
    require(
        Instruments.read(l, outside).kind() == Instruments.Contact.UNKNOWN && !l.isLoaded(outside),
        "chunk loaded");
    p.setPos(9.5, 298, 9.5);
    p.setXRot(90);
    p.setItemInHand(MAIN_HAND, stack("depth_gauge"));
    var gauge = p.getMainHandItem();
    require(
        gauge.use(l, p, MAIN_HAND).getResult().consumesAction()
            && !gauge.use(l, p, MAIN_HAND).getResult().consumesAction()
            && Abilities.remaining(p, "gauge") == 40,
        "gauge cooldown");
    System.out.println(
        "PROBE Echo threshold, reach, full inventory, dimension, gauge solid/fluid/unknown/256 and"
            + " cooldown");
  }
}
