package testmod;

import static net.minecraft.world.InteractionHand.*;
import static net.minecraft.world.level.block.Blocks.*;
import static testmod.GearProbe.*;
import static testmod.Probe.require;

import descent.gear.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

final class ToolProbe {
  static void put(ServerLevel l, BlockPos pos, Block block) {
    l.setBlock(pos, block.defaultBlockState(), 18);
  }

  static void row(ServerLevel l, BlockPos pos) {
    for (int dx = -2; dx <= 2; dx++) put(l, pos.east(dx), STONE);
  }

  static BlockPos protect;
  static int events;

  static void intercept(BlockEvent.BreakEvent e) {
    events++;
    if (e.getPos().equals(protect)) e.setCanceled(true);
  }

  static void hammer(ServerLevel l) {
    NeoForge.EVENT_BUS.addListener(ToolProbe::intercept);
    var p = player(l);
    p.setYRot(0);
    p.setYHeadRot(0);
    var pos = new BlockPos(8, 202, 11);
    var side = p.getDirection().getClockWise();
    var a = pos.relative(side);
    var b = pos.relative(side.getOpposite());
    var tool = stack("seam_hammer");
    p.setItemInHand(MAIN_HAND, tool);
    row(l, pos);
    events = 0;
    require(
        p.gameMode.destroyBlock(pos)
            && l.isEmptyBlock(a)
            && l.isEmptyBlock(b)
            && l.isEmptyBlock(pos)
            && !l.isEmptyBlock(pos.east(2))
            && !l.isEmptyBlock(pos.west(2))
            && events == 3
            && tool.getDamageValue() == 3,
        "row events " + events + " wear " + tool.getDamageValue());
    row(l, pos);
    p.setShiftKeyDown(true);
    require(
        p.gameMode.destroyBlock(pos)
            && !l.isEmptyBlock(a)
            && !l.isEmptyBlock(b)
            && tool.getDamageValue() == 4,
        "precision");
    p.setShiftKeyDown(false);
    row(l, pos);
    protect = pos;
    require(
        !p.gameMode.destroyBlock(pos)
            && !l.isEmptyBlock(a)
            && !l.isEmptyBlock(pos)
            && !l.isEmptyBlock(b)
            && tool.getDamageValue() == 4,
        "cancel centre");
    protect = a;
    require(
        p.gameMode.destroyBlock(pos)
            && !l.isEmptyBlock(a)
            && !l.isEmptyBlock(b)
            && tool.getDamageValue() == 5,
        "cancel side");
    protect = null;
    row(l, pos);
    put(l, a, DIAMOND_ORE);
    put(l, b, CHEST);
    require(
        p.gameMode.destroyBlock(pos)
            && l.getBlockState(a).is(DIAMOND_ORE)
            && l.getBlockState(b).is(CHEST),
        "ore or container");
    var gearbox =
        net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "gearbox"));
    if (gearbox.isPresent()) {
      row(l, pos);
      put(l, a, gearbox.get());
      var original = l.getBlockEntity(a);
      require(
          original != null
              && p.gameMode.destroyBlock(pos)
              && l.getBlockState(a).is(gearbox.get())
              && original == l.getBlockEntity(a)
              && l.isEmptyBlock(b),
          "Create equipment");
      System.out.println("PROBE Create gearbox preserved during side cut");
    }
    row(l, pos);
    put(l, a.above(), WATER);
    require(p.gameMode.destroyBlock(pos) && !l.isEmptyBlock(a) && !l.isEmptyBlock(b), "fluid");
    put(l, a.above(), AIR);
    row(l, pos);
    put(l, pos, DEEPSLATE);
    require(p.gameMode.destroyBlock(pos) && !l.isEmptyBlock(a) && !l.isEmptyBlock(b), "mismatch");
    row(l, pos);
    tool.setDamageValue(1023);
    require(
        p.gameMode.destroyBlock(pos) && !l.isEmptyBlock(a) && !l.isEmptyBlock(b) && tool.isEmpty(),
        "last use");
    row(l, pos);
    p.setItemInHand(MAIN_HAND, new ItemStack(Items.NETHERITE_PICKAXE));
    require(
        p.gameMode.destroyBlock(pos) && !l.isEmptyBlock(a) && !l.isEmptyBlock(b),
        "ordinary pick changed");
    row(l, pos);
    p.setItemInHand(MAIN_HAND, stack("seam_hammer"));
    p.setPos(8, 230, 8);
    require(SeamCut.start(p, pos, p.getMainHandItem()) == null, "hammer beyond reach");
    System.out.println(
        "PROBE Seam Hammer row, 3 wear, 3 events, protections, precision, fluids, ores, container,"
            + " breakage & normal pick");
  }

  static void reel(ServerLevel l) {
    var p = player(l);
    p.setXRot(0);
    p.setYRot(0);
    p.setYHeadRot(0);
    p.setPos(5.5, 240, 2.5);
    var a = new BlockPos(5, 241, 9);
    put(l, a, STONE);
    var stack = stack("belay_reel");
    var reel = stack.getItem();
    p.setItemInHand(MAIN_HAND, stack);
    require(
        !reel.use(l, p, MAIN_HAND).getResult().consumesAction() && BelayReel.line(p) == null,
        "no string");
    var string = new ItemStack(Items.STRING, 8);
    p.setItemInHand(OFF_HAND, string);
    p.setYRot(180);
    p.setYHeadRot(180);
    require(
        !reel.use(l, p, MAIN_HAND).getResult().consumesAction() && string.getCount() == 8,
        "no anchor");
    p.setYRot(0);
    p.setYHeadRot(0);
    require(
        reel.use(l, p, MAIN_HAND).getResult().consumesAction()
            && p.isUsingItem()
            && BelayReel.line(p).block.equals(a)
            && string.getCount() == 7,
        "attach");
    p.setPos(5.5, 231, 2.5);
    p.setDeltaMovement(0, -1, 0);
    p.fallDistance = 10;
    reel.onUseTick(l, p, stack, 72000);
    require(
        p.getDeltaMovement().y >= -.216
            && p.getDeltaMovement().y < 0
            && p.fallDistance == 0
            && stack.getDamageValue() == 2,
        "descent");
    p.setPos(5.5, 214, 2.5);
    p.setShiftKeyDown(true);
    reel.onUseTick(l, p, stack, 71999);
    require(
        p.getDeltaMovement().y >= -.046
            && p.getDeltaMovement().y < 0
            && stack.getDamageValue() == 6,
        "brake");
    p.setPos(5.5, 208, 2.5);
    reel.onUseTick(l, p, stack, 71998);
    require(
        !p.isUsingItem() && BelayReel.line(p) == null && stack.getDamageValue() == 8, "32 limit");
    p.setPos(5.5, 240, 2.5);
    p.getCooldowns().removeCooldown(reel);
    p.setShiftKeyDown(false);
    require(reel.use(l, p, MAIN_HAND).getResult().consumesAction(), "reattach");
    put(l, a, AIR);
    reel.onUseTick(l, p, stack, 72000);
    require(BelayReel.line(p) == null && !p.isUsingItem(), "anchor removed");
    put(l, a, STONE);
    reel.use(l, p, MAIN_HAND);
    p.releaseUsingItem();
    require(BelayReel.line(p) == null, "released");
    stack.setDamageValue(stack.getMaxDamage() - 1);
    require(reel.use(l, p, MAIN_HAND).getResult().consumesAction(), "worn attach");
    p.setPos(5.5, 235, 2.5);
    reel.onUseTick(l, p, stack, 72000);
    require(
        stack.isEmpty() && BelayReel.line(p) == null && !p.isUsingItem(),
        "reel break "
            + stack.isEmpty()
            + " "
            + (BelayReel.line(p) == null)
            + " "
            + p.isUsingItem());
    System.out.println(
        "PROBE reel string, range, descent, brake, wear, 32 limit, lost anchor, release &"
            + " breakage");
  }
}
