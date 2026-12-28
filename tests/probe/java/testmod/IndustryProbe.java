package testmod;

import static testmod.LiftProbe.*;
import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.industry.LiftNetwork.Action;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;

final class IndustryProbe {
  static void advance(ServerLevel l, BlockPos at) {
    l.getBlockState(at).tick(l, at, l.random);
  }

  static BlockHitResult hit(BlockPos p) {
    return new BlockHitResult(Vec3.atCenterOf(p), Direction.UP, p, false);
  }

  static void start(ServerLevel l, ServerPlayer p, BlockPos at) {
    p.setShiftKeyDown(true);
    l.getBlockState(at).useWithoutItem(l, p, hit(at));
    p.setShiftKeyDown(false);
  }

  static Industry.Works claim(ServerLevel l, BlockPos pos, ServerPlayer p) {
    var state = l.getBlockState(pos);
    state.getBlock().setPlacedBy(l, pos, state, p, ItemStack.EMPTY);
    return (Industry.Works) l.getBlockEntity(pos);
  }

  static void run(ServerLevel l, ServerPlayer p, boolean create) {
    var at = new BlockPos(7, -417, 7);
    var air = Blocks.AIR.defaultBlockState();
    for (var b : BlockPos.betweenClosed(at.offset(-4, -9, -4), at.offset(4, 3, 4)))
      l.setBlock(b, b.getY() < at.getY() ? Blocks.STONE.defaultBlockState() : air, 2);
    p.setPos(Vec3.atBottomCenterOf(at.east(4)));
    p.setShiftKeyDown(false);
    l.setBlock(at, block("descent:tunnel_borer").defaultBlockState(), 3);
    var machine = claim(l, at, p);
    var port = machine.port;
    require(
        port.insertItem(0, new ItemStack(Items.COAL, 4), false).isEmpty() != create, "fuel path");
    port.insertItem(1, new ItemStack(block("descent:shaft_brace"), 4), false);
    port.insertItem(2, new ItemStack(block("descent:lift_station"), 3), false);
    if (create) {
      l.setBlock(at.above(), block("descent:crown_drive").defaultBlockState(), 3);
      l.setBlock(
          at.above(2),
          block("create:creative_motor")
              .defaultBlockState()
              .setValue(BlockStateProperties.FACING, Direction.DOWN),
          3);
      for (int i = 0; i < 24; i++) l.tick(() -> false);
      require(((LiftWorks.Drive) l.getBlockEntity(at.above())).rpm() != 0, "motor");
    }
    boolean added = !l.players().contains(p) && l.players().add(p);
    try {
      start(l, p, at);
      for (int n = 1; n <= 4; n++) {
        advance(l, at);
        require(
            l.getBlockState(at.below(n)).is(block("descent:rotary_head")),
            "stroke " + n + " " + machine.saveCustomOnly(l.registryAccess()).getString("Status"));
      }
      require(port.getStackInSlot(0).getCount() == (create ? 0 : 2), "borer fuel");
      require(
          port.extractItem(3, 64, false).getCount() + port.extractItem(4, 64, false).getCount()
              == 100,
          "5x5 drops");
      for (int x = -2; x <= 2; x++)
        for (int z = -2; z <= 2; z++) {
          var s = l.getBlockState(at.offset(x, -4, z));
          require(
              Math.abs(x) == 2 && Math.abs(z) == 2
                  ? s.is(block("descent:shaft_brace"))
                  : Math.abs(x) < 2 && z == 1
                      ? s.getBlock() instanceof LiftStation
                      : x == 0 && z == 0 || s.isAir(),
              "supports");
        }
      var hazard = at.offset(2, -5, 2);
      for (var obstacle : new Block[] {Blocks.BEDROCK, Blocks.CHEST, Blocks.WATER}) {
        l.setBlock(hazard, obstacle.defaultBlockState(), 2);
        if (!l.getBlockState(at).getValue(Industry.ON)) start(l, p, at);
        advance(l, at);
        require(
            !l.getBlockState(at).getValue(Industry.ON)
                && l.isEmptyBlock(at.below(4))
                && l.getBlockState(at.below(5)).is(Blocks.STONE)
                && l.getBlockState(hazard).is(obstacle),
            "hazard " + obstacle);
      }
      l.setBlock(hazard, Blocks.STONE.defaultBlockState(), 2);
      // Block every output slot, check that even the first cell stays intact.
      var save = machine.saveCustomOnly(l.registryAccess());
      var filled = save.copy();
      var buffer = new net.neoforged.neoforge.items.ItemStackHandler(30);
      for (int i = 0; i < 3; i++) buffer.setStackInSlot(i, port.getStackInSlot(i).copy());
      for (int i = 3; i < 30; i++) buffer.setStackInSlot(i, new ItemStack(Items.DIRT, 64));
      filled.put("Stock", buffer.serializeNBT(l.registryAccess()));
      machine.loadCustomOnly(filled, l.registryAccess());
      start(l, p, at);
      advance(l, at);
      require(
          l.getBlockState(at.below(5)).is(Blocks.STONE)
              && machine
                  .saveCustomOnly(l.registryAccess())
                  .getString("Status")
                  .equals("Output full"),
          "full storage");
      machine.loadCustomOnly(save, l.registryAccess());
      if (create) l.setBlock(at.above(), air, 3);
      else l.setBlock(at.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
      start(l, p, at);
      advance(l, at);
      require(
          !l.getBlockState(at).getValue(Industry.ON)
              && l.getBlockState(at.below(5)).is(Blocks.STONE),
          "interlock");
      var rig = at.west(3);
      l.setBlock(rig, block("descent:drill_rig").defaultBlockState(), 3);
      var drill = claim(l, rig, p);
      drill.port.insertItem(0, new ItemStack(Items.COAL), false);
      start(l, p, rig);
      advance(l, rig);
      require(drill.port.extractItem(3, 1, false).is(Items.COBBLESTONE), "pilot drill");
      start(l, p, rig);
      l.setBlock(at.east(4).below(), Blocks.IRON_ORE.defaultBlockState(), 2);
      var scan =
          new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:ore_scanner")));
      p.setItemInHand(InteractionHand.MAIN_HAND, scan);
      scan.use(l, p, InteractionHand.MAIN_HAND);
      require(
          Journal.read(p).getBoolean("scanned") && Journal.read(p).getBoolean("bored"), "journal");
      p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
      System.out.println(
          "PROBE 5x5 borer, 100 drops, braces, 3 stops, hazards, interlock, pilot drill and scan");
    } finally {
      if (added) l.players().remove(p);
    }
  }

  static void contracts(ServerLevel l, ServerPlayer p, BlockPos dest, BlockPos source) {
    var bill = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:waybill")));
    p.setItemInHand(InteractionHand.MAIN_HAND, bill);
    for (var b : new BlockPos[] {dest, source}) {
      claim(l, b, p);
      l.getBlockState(b).useItemOn(bill, l, p, InteractionHand.MAIN_HAND, hit(b));
    }
    var input = ((Industry.Works) l.getBlockEntity(source)).port;
    var receiver = ((Industry.Works) l.getBlockEntity(dest)).port;
    input.insertItem(2, new ItemStack(Items.IRON_INGOT, 16), false);
    advance(l, source);
    advance(l, source);
    require(
        input.getStackInSlot(2).getCount() == 8 && input.extractItem(4, 64, false).getCount() == 1,
        "contract payment and backpressure");
    advance(l, dest);
    advance(l, dest);
    require(receiver.extractItem(5, 64, false).getCount() == 6, "one parcel");
    var belt = ((Industry.Works) l.getBlockEntity(dest.east(2))).port;
    belt.insertItem(0, new ItemStack(Items.RAW_IRON), false);
    advance(l, dest.east(2));
    advance(l, dest.east());
    receiver.insertItem(0, new ItemStack(Items.COAL), false);
    advance(l, dest);
    require(receiver.extractItem(3, 1, false).is(Items.IRON_INGOT), "belt and furnace");
    System.out.println("PROBE two settlement contracts, backpressure, belt and smelting");
  }

  static void lifts(ServerLevel l, ServerPlayer p, ServerPlayer partner, BlockPos a, BlockPos b) {
    var third =
        new ServerPlayer(
            l.getServer(),
            l,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Third"),
            ClientInformation.createDefault());
    third.connection = p.connection;
    for (var c : BlockPos.betweenClosed(a.south(2), b.south(2).east().above(3)))
      l.setBlock(c, Blocks.AIR.defaultBlockState(), 2);
    for (var stop : new BlockPos[] {a, b}) l.setBlock(stop.south(2), l.getBlockState(a), 2);
    third.setPos(Vec3.atBottomCenterOf(b.south(2).above()));
    var gate = b.east().above();
    l.setBlock(gate, block("descent:landing_gate").defaultBlockState(), 2);
    require(
        Lift.dispatch(l, b, a, p, Action.CREW) == null
            && l.getBlockState(gate).getValue(BlockStateProperties.OPEN),
        "crew gate");
    var lift = (Lift) p.getVehicle();
    require(
        lift.lanes() == 3
            && Lift.board(partner, b.south(), -1) == null
            && Lift.board(third, b.south(2), -1) == null
            && third.getVehicle() == lift,
        "crew boarding");
    tick(lift, 120);
    require(
        third.blockPosition().equals(a.south(2).above()) && p.blockPosition().equals(a.above()),
        "crew landing " + third.position());
    ((LiftPanel.Sign) l.getBlockEntity(a.west().above())).paint(0x3388ff);
    require(Lift.dispatch(l, a, b, p, Action.EXPRESS) == null, "fast");
    lift = (Lift) p.getVehicle();
    l.setBlock(a.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
    double y = lift.getY();
    tick(lift, 12);
    require(
        lift.getY() == y && lift.braked() && lift.express() && lift.paint() == 0x3388ff, "brake");
    l.setBlock(a.north(), Blocks.AIR.defaultBlockState(), 3);
    tick(lift, 60);
    require(p.blockPosition().equals(b.above()), "express landing");
    p.setPos(Vec3.atBottomCenterOf(b.south().above()));
    for (var track : new BlockPos[] {a, b})
      l.setBlock(track.above(), Blocks.RAIL.defaultBlockState(), 2);
    var cart = net.minecraft.world.entity.EntityType.MINECART.create(l);
    cart.moveTo(Vec3.atBottomCenterOf(a.above()));
    l.addFreshEntity(cart);
    require(Lift.dispatch(l, a, b, p, Action.CART) == null && cart.isPassenger(), "cart boarding");
    tick((Lift) cart.getVehicle(), 120);
    require(cart.blockPosition().equals(b.above()) && !cart.isPassenger(), "cart landing");
    cart.discard();
    for (var track : new BlockPos[] {a, b})
      l.setBlock(track.above(), Blocks.AIR.defaultBlockState(), 2);
    l.setBlock(gate, Blocks.AIR.defaultBlockState(), 2);
    System.out.println("PROBE crew, landing gate, paint, brake, express and cart");
  }
}
