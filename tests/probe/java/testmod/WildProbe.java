package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

final class WildProbe {
  static void check(ServerLevel l, ServerPlayer p) {
    var pos = new BlockPos(6, -360, 6);
    for (var b : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 4, 2)))
      l.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
    var bloom = Wildlife.BLOOM.get().defaultBlockState();
    l.setBlock(pos, bloom, 3);
    var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
    require(bloom.useWithoutItem(l, p, hit).consumesAction(), "bloom harvest");
    var m = Wildlife.MOTH.get().create(l);
    m.moveTo(Vec3.atCenterOf(pos.above()));
    for (int tick : new int[] {60, 160, 320}) {
      m.tickCount = tick;
      m.aiStep();
    }
    require(l.getBlockState(pos) == bloom, "pollination");
    var g = Wildlife.GRAZER.get().create(l);
    g.moveTo(Vec3.atBottomCenterOf(pos.above()));
    g.setHealth(5);
    g.tickCount = 100;
    g.aiStep();
    require(
        g.getHealth() == 9 && l.getBlockState(pos).getValue(Wildlife.Bloom.AGE) == 0, "grazing");
    var hand = InteractionHand.MAIN_HAND;
    var original = p.getItemInHand(hand);
    var pods = new ItemStack(Wildlife.POD.get(), 2);
    p.setItemInHand(hand, pods);
    g.interact(p, hand);
    g.interact(p, hand);
    require(g.getHealth() == 15 && pods.getCount() == 1, "feeding cooldown");
    p.setItemInHand(hand, original);
    var h = Wildlife.HUNTER.get().create(l);
    h.setTarget(g);
    require(h.getTarget() == g, "prey");
    System.out.println("PROBE pollination, grazing, feeding and prey passed");
  }
}
