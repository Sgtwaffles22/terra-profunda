package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.industry.LiftNetwork.*;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;

final class LiftProbe {
  static Block block(String id) {
    return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
  }

  static void tick(Lift lift, int n) {
    for (int i = 0; i < n && !lift.isRemoved(); i++) {
      lift.tickCount++;
      lift.tick();
    }
  }

  static Lift car(ServerLevel l, BlockPos at) {
    return l.getEntitiesOfClass(Lift.class, new AABB(at.east()).inflate(.2, 3, .2)).getFirst();
  }

  static void check(ServerLevel l, ServerPlayer p) {
    var a = new BlockPos(6, -745, 6);
    var b = a.above(26);
    var mid = a.above(12);
    var chunks = l.getChunkSource();
    long limit = System.nanoTime() + 30000000000L;
    // Run the power network inside the spawn area. A forced terrain ticket alone
    // can leave the entity section data pending during GameTest server startup.
    boolean forced = l.setChunkForced(0, 0, true);
    try {
      while (!chunks.isPositionTicking(net.minecraft.world.level.ChunkPos.asLong(a))) {
        require(System.nanoTime() < limit, "winch chunk");
        if (!chunks.pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(100000L);
      }
      for (int i = 0; i < 5; i++) l.tick(() -> false);
      require(
          l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(a)),
          "winch entities not loaded");
      var air = Blocks.AIR.defaultBlockState();
      for (var pos : BlockPos.betweenClosed(a.west().below(3), b.south().east().above(3)))
        l.setBlock(pos, air, 2);
      var station =
          block("descent:lift_station")
              .defaultBlockState()
              .setValue(LiftStation.FACING, Direction.EAST);
      for (var floor : new BlockPos[] {a, b, mid}) {
        l.setBlock(floor, station, 2);
        l.setBlock(floor.south(), station, 2);
        l.setBlock(floor.west(), block("descent:freight_dock").defaultBlockState(), 2);
        l.setBlock(
            floor.west().above(),
            block("descent:lift_panel")
                .defaultBlockState()
                .setValue(LiftPanel.FACING, Direction.EAST),
            2);
      }
      var panel = a.west().above();
      var sign = (LiftPanel.Sign) l.getBlockEntity(panel);
      sign.rename("Ore works");
      require("Ore works".equals(sign.getUpdateTag(l.registryAccess()).getString("Label")), "name");
      p.setPos(Vec3.atBottomCenterOf(a.above()));
      LiftNetwork.dispatch(p, new Request(panel.above(100), b.getY(), Action.RIDE));
      require(!p.isPassenger(), "remote dispatch");
      LiftNetwork.dispatch(p, new Request(panel, b.getY(), Action.PAIR));
      var lift = (Lift) p.getVehicle();
      require(lift != null && lift.open() && lift.wide(), "pair");
      var partner =
          new ServerPlayer(
              l.getServer(),
              l,
              new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Second"),
              ClientInformation.createDefault());
      partner.connection = p.connection;
      partner.setPos(Vec3.atBottomCenterOf(a.south().above()));
      require(Lift.board(partner, a.south(), 1) == null && partner.getVehicle() == lift, "join");
      tick(lift, 15);
      require(Math.abs(p.distanceTo(partner) - 1) < .01 && !lift.open(), "rider spacing");
      tick(lift, 100);
      require(
          !p.isPassenger()
              && !partner.isPassenger()
              && p.blockPosition().equals(b.above())
              && partner.blockPosition().equals(b.above().south()),
          "pair arrival " + p.position() + partner.position());
      System.out.println(
          "PROBE lift panel range, label, paired riders, direct travel past intermediate station");
      IndustryProbe.lifts(l, p, partner, a, b);
      var src = l.getCapability(Capabilities.ItemHandler.BLOCK, a.west(), Direction.NORTH);
      var dst = l.getCapability(Capabilities.ItemHandler.BLOCK, b.west(), Direction.UP);
      require(src != null && dst != null, "dock capability");
      require(src.insertItem(0, new ItemStack(Items.COPPER_INGOT, 42), false).isEmpty(), "fill");
      for (int i = 0; i < 3; i++) {
        require(Lift.dispatch(l, a, b, p, Action.FREIGHT) == null, "freight dispatch");
        var freight = car(l, a);
        require(
            freight.freight() && "busy".equals(Lift.dispatch(l, b, a, null, Action.CALL)), "lock");
        tick(freight, 8);
        if (i == 0) l.setBlock(mid.east(), Blocks.STONE.defaultBlockState(), 2);
        if (i == 1) dst.insertItem(0, new ItemStack(Items.STONE), false);
        tick(freight, 100);
        require(freight.isRemoved(), "cargo cleanup");
        if (i < 2) {
          l.setBlock(mid.east(), air, 2);
          if (i == 1) require(dst.extractItem(0, 64, false).is(Items.STONE), "dock changed");
          require(
              src.getStackInSlot(0).getCount() == 42 && dst.getStackInSlot(0).isEmpty(),
              "lost cargo");
        }
      }
      require(
          src.getStackInSlot(0).isEmpty() && dst.getStackInSlot(0).getCount() == 42,
          "wrong transfer");
      l.setBlock(b.west(2), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
      var sent = car(l, b);
      tick(sent, 110);
      var middle = l.getCapability(Capabilities.ItemHandler.BLOCK, mid.west(), Direction.SOUTH);
      require(
          middle.getStackInSlot(0).getCount() == 42 && dst.getStackInSlot(0).isEmpty(),
          "pulse delivery");
      System.out.println("PROBE redstone freight dispatch to nearest dock");
      l.setBlock(panel.west(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
      var called = car(l, mid);
      tick(called, 60);
      require(called.open() && called.getBlockY() == a.getY(), "call");
      tick(called, 401);
      require(called.isRemoved(), "park timeout");
      System.out.println(
          "PROBE item capability, cargo obstruction, full dock, delivery, redstone call and idle"
              + " timeout");
      boolean create = net.neoforged.fml.ModList.get().isLoaded("create");
      require(
          create
              == l.getRecipeManager()
                  .byKey(ResourceLocation.parse("descent:lift_winch"))
                  .isPresent(),
          "winch recipe");
      IndustryProbe.run(l, p, create);
      RailProbe.run(l, p, create);
      if (!create) return;
      var winch = block("descent:lift_winch");
      l.setBlock(a.below(), winch.defaultBlockState(), 3);
      p.setPos(Vec3.atBottomCenterOf(a.above()));
      require("power".equals(Lift.board(p, a, 1)), "no rotation");
      var motor =
          block("create:creative_motor")
              .defaultBlockState()
              .setValue(BlockStateProperties.FACING, Direction.UP);
      l.setBlock(a.below(2), motor, 3);
      for (int i = 0; i < 24; i++) l.tick(() -> false);
      float rpm = LiftWorks.rpm(l, a);
      var network =
          l.getBlockEntity(a.below()).saveCustomOnly(l.registryAccess()).getCompound("Network");
      require(network.getFloat("Stress") == 4 * rpm, "winch stress");
      require(rpm > 0, "powered winch " + rpm);
      require(Lift.board(p, a, 1) == null, "powered boarding");
      var powered = (Lift) p.getVehicle();
      tick(powered, 5);
      require(powered.getY() > a.getY() + .75, "no motion");
      l.setBlock(a.below(2), air, 3);
      for (int i = 0; i < 4; i++) l.tick(() -> false);
      double before = powered.getY();
      tick(powered, 10);
      require(
          p.isPassenger() && powered.getY() == before && !powered.running(),
          "brake " + LiftWorks.rpm(l, a));
      l.setBlock(a.below(2), motor, 3);
      for (int i = 0; i < 24; i++) l.tick(() -> false);
      tick(powered, 210);
      require(!p.isPassenger() && p.blockPosition().equals(mid.above()), "restart");
      p.setPos(Vec3.atBottomCenterOf(a.above()));
      require(Lift.board(p, a, 1) == null, "brake test");
      var stranded = (Lift) p.getVehicle();
      tick(stranded, 8);
      l.setBlock(a.below(2), air, 3);
      for (int i = 0; i < 4; i++) l.tick(() -> false);
      tick(stranded, 201);
      require(
          stranded.isRemoved() && !p.isPassenger() && p.blockPosition().equals(a.above()),
          "power abort");
      System.out.println("PROBE Create stress and timed abort");
      System.out.println(
          "PROBE Create lift winch "
              + rpm
              + " RPM, power requirement, movement, brake and restart");
    } finally {
      if (forced) l.setChunkForced(0, 0, false);
    }
  }
}
