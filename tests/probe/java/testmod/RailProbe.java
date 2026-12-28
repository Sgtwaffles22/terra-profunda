package testmod;

import static descent.industry.Industry.Kind.*;
import static testmod.IndustryProbe.*;
import static testmod.LiftProbe.*;
import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.industry.LiftNetwork.Action;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;

final class RailProbe {
  static Industry.Works put(ServerLevel l, BlockPos p, Industry.Kind kind, Direction dir) {
    l.setBlock(p, Industry.block(kind).defaultBlockState().setValue(Industry.FACE, dir), 3);
    return (Industry.Works) l.getBlockEntity(p);
  }

  static void motor(ServerLevel l, BlockPos p, boolean create) {
    if (!create) return;
    l.setBlock(p.above(), block("descent:crown_drive").defaultBlockState(), 3);
    l.setBlock(
        p.above(2),
        block("create:creative_motor")
            .defaultBlockState()
            .setValue(BlockStateProperties.FACING, Direction.DOWN),
        3);
    for (int i = 0; i < 20; i++) l.tick(() -> false);
  }

  static void run(ServerLevel l, ServerPlayer player, boolean create) {
    var at = new BlockPos(7, -310, 7);
    for (int m = 0; m < 4; m++) {
      var dir = m % 2 == 0 ? Direction.EAST : Direction.NORTH;
      var origin = at.below(14 * m);
      var air = Blocks.AIR.defaultBlockState();
      for (var b : BlockPos.betweenClosed(origin.offset(-6, -2, -6), origin.offset(6, 9, 6)))
        l.setBlock(
            b,
            b.getY() < origin.getY() || m < 3 && b.getY() <= origin.getY() + 7
                ? Blocks.STONE.defaultBlockState()
                : air,
            2);
      put(l, origin, m == 3 ? TRACK_LAYER : HORIZONTAL_BORER, dir);
      var w = claim(l, origin, player);
      motor(l, origin, create);
      player.setPos(Vec3.atBottomCenterOf(origin.relative(dir.getOpposite(), 2)));
      var rail = create ? block("create:track") : Blocks.RAIL;
      var control = w.port;
      control.insertItem(0, new ItemStack(Items.COAL, 3), false);
      control.insertItem(1, new ItemStack(block("descent:shaft_brace"), 6), false);
      control.insertItem(2, new ItemStack(rail, 10), false);
      int profile = m == 3 ? 1 : m;
      BoreMenu.apply(player, new BoreMenu.Select(origin, profile));
      BoreMenu.apply(player, new BoreMenu.Select(origin, 3));
      BoreMenu.apply(player, new BoreMenu.Select(origin, (profile + 1) % 3));
      boolean added = !l.players().contains(player) && l.players().add(player);
      try {
        var center = origin.relative(dir);
        var side = dir.getClockWise();
        int r = 3 + profile, top = profile == 0 ? 5 : 7;
        var hazard = center.relative(side, r).above(top);
        if (m < 3) {
          l.setBlock(hazard, Blocks.CHEST.defaultBlockState(), 2);
          advance(l, origin);
          require(
              !l.getBlockState(origin).getValue(Industry.ON)
                  && l.getBlockState(center).is(Blocks.STONE)
                  && control.getStackInSlot(2).getCount() == 10,
              "horizontal obstacle");
          l.setBlock(hazard, Blocks.STONE.defaultBlockState(), 2);
          BoreMenu.apply(player, new BoreMenu.Select(origin, 3));
        }
        advance(l, origin);
        advance(l, origin);
        var tag = w.saveCustomOnly(l.registryAccess());
        require(
            tag.getInt("Profile") == profile && tag.getInt("Depth") == 2,
            "horizontal profile " + m + " " + tag.getString("Status"));
        for (int x = -r; x <= r; x++) {
          var b = center.relative(side, x);
          if (profile == 2 ? Math.abs(x) == 2 : x == 0) {
            require(
                l.getBlockState(b).is(rail) && l.getBlockState(b.relative(dir)).is(rail),
                "rails " + m + " " + b + " " + l.getBlockState(b));
            if (create)
              require(
                  l.getBlockState(b).toString().contains(dir == Direction.EAST ? "xo" : "zo"),
                  "track angle");
          } else if (m < 3)
            require(
                Math.abs(x) == r
                    ? l.getBlockState(b).is(block("descent:tunnel_lining"))
                    : l.isEmptyBlock(b),
                "clearance " + x);
        }
        if (m < 3) {
          require(l.getBlockState(center.above(top)).is(block("descent:tunnel_lamp")), "lamp");
          int drops = 0;
          for (int i = 4; i < control.getSlots(); i++)
            drops += control.getStackInSlot(i).getCount();
          require(drops == 2 * (2 * r + 1) * (top + 2), "drops " + drops);
        }
        require(control.getStackInSlot(2).getCount() == (profile == 2 ? 6 : 8), "rail costs");
        BoreMenu.apply(player, new BoreMenu.Select(origin, 4));
      } finally {
        if (added) l.players().remove(player);
      }
    }
    System.out.println(
        "PROBE three horizontal profiles, layer, both axes, guarded cuts, rail cost and drops");
    train(l, player);
    large(l, player, create);
  }

  static void train(ServerLevel l, ServerPlayer p) {
    var a = new BlockPos(3, -382, 7);
    var b = a.east(9);
    for (var pos : BlockPos.betweenClosed(a.offset(-1, -1, -2), b.offset(1, 5, 2)))
      l.setBlock(
          pos,
          pos.getY() < a.getY() ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(),
          2);
    for (int i = 0; i <= 9; i++)
      l.setBlock(
          a.east(i),
          Blocks.RAIL
              .defaultBlockState()
              .setValue(BlockStateProperties.RAIL_SHAPE, RailShape.EAST_WEST),
          2);
    var dep = put(l, a.above(3), DEPOT, Direction.EAST);
    put(l, b.above(3), DEPOT, Direction.WEST);
    var src = put(l, a.above(3).north(), WAREHOUSE, Direction.EAST);
    var dst = put(l, b.above(3).north(), WAREHOUSE, Direction.WEST);
    var signal = a.east(4).below();
    put(l, signal, RAIL_SIGNAL, Direction.EAST);
    p.setPos(Vec3.atBottomCenterOf(a.north()));
    require(Transit.dispatch(dep, p), "board train");
    var train = (Transit) p.getVehicle();
    l.setBlock(signal.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
    for (int i = 0; i < 24; i++) train.tick();
    require(train.getBlockX() == 6 && train.isVehicle(), "red signal " + train.position());
    l.setBlock(signal.north(), Blocks.AIR.defaultBlockState(), 3);
    for (int i = 0; i < 50 && !train.isRemoved(); i++) train.tick();
    require(
        train.isRemoved() && !p.isPassenger() && Journal.read(p).getBoolean("train"),
        "train arrival");
    src.port.insertItem(0, new ItemStack(Items.IRON_INGOT, 31), false);
    require(Transit.dispatch(dep, null), "send");
    var load = l.getEntitiesOfClass(Transit.class, new AABB(a)).getFirst();
    for (int i = 0; i < 50 && !load.isRemoved(); i++) load.tick();
    require(
        src.port.getStackInSlot(0).isEmpty() && dst.port.getStackInSlot(0).getCount() == 31,
        "automatic unload");
    require(dst.saveCustomOnly(l.registryAccess()).getBoolean("Received"), "automatic return lock");
    src.port.insertItem(0, new ItemStack(Items.GOLD_INGOT, 4), false);
    require(Transit.dispatch(dep, null), "send second shipment");
    var changed = l.getEntitiesOfClass(Transit.class, new AABB(a)).getFirst();
    src.port.extractItem(0, 1, false);
    for (int i = 0; i < 50 && !changed.isRemoved(); i++) changed.tick();
    require(
        src.port.getStackInSlot(0).getCount() == 3 && dst.port.getStackInSlot(1).isEmpty(),
        "source changed");
    var branch = signal.above().south(5);
    for (int n = 1; n <= 5; n++) {
      var pos = signal.above().south(n);
      l.setBlock(pos.below(), Blocks.STONE.defaultBlockState(), 2);
      for (int y = 1; y <= 3; y++) l.setBlock(pos.above(y), Blocks.AIR.defaultBlockState(), 2);
      l.setBlock(pos, Blocks.RAIL.defaultBlockState(), 2);
    }
    put(l, branch.above(3), DEPOT, Direction.NORTH);
    put(l, signal, RAIL_SWITCH, Direction.EAST);
    l.setBlock(signal.north(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
    advance(l, signal);
    require(
        l.getBlockState(signal.above()).getValue(BlockStateProperties.RAIL_SHAPE)
            == RailShape.SOUTH_WEST,
        "switch shape");
    p.setPos(Vec3.atBottomCenterOf(a.north()));
    require(Transit.dispatch(dep, p), "switch departure");
    var express = (Transit) p.getVehicle();
    for (int i = 0; i < 50 && !express.isRemoved(); i++) express.tick();
    require(
        express.isRemoved() && express.blockPosition().equals(branch),
        "branch destination " + express.position());
    for (var k : new Industry.Kind[] {CRUSHER, INDUSTRIAL_SMELTER}) {
      var pos = a.north(2);
      var work = put(l, pos, k, Direction.EAST);
      work.port.insertItem(0, new ItemStack(Items.COAL), false);
      work.port.insertItem(
          1, new ItemStack(k == CRUSHER ? Items.IRON_ORE : Items.RAW_IRON, 4), false);
      advance(l, pos);
      require(work.port.getStackInSlot(3).getCount() == (k == CRUSHER ? 2 : 4), "processing");
    }
    System.out.println(
        "PROBE passenger train, red signal, switched route, manifest change, automatic freight"
            + " unload, processing");
  }

  static void large(ServerLevel l, ServerPlayer p, boolean create) {
    var a = new BlockPos(4, -237, 7);
    var b = a.above(12);
    var air = Blocks.AIR.defaultBlockState();
    for (var pos : BlockPos.betweenClosed(a.offset(-2, -3, -3), b.offset(6, 3, 3)))
      l.setBlock(pos, air, 2);
    for (var at : new BlockPos[] {a, b})
      l.setBlock(
          at,
          block("descent:lift_station")
              .defaultBlockState()
              .setValue(LiftStation.FACING, Direction.EAST),
          2);
    p.setPos(Vec3.atBottomCenterOf(a.above()));
    var obstacle = a.east(5).above(6).south(2);
    l.setBlock(obstacle, Blocks.STONE.defaultBlockState(), 2);
    require("blocked".equals(Lift.dispatch(l, a, b, p, Action.CABIN5)), "outer wall");
    l.setBlock(obstacle, air, 2);
    require(Lift.dispatch(l, a, b, p, Action.CABIN5) == null, "5 cabin");
    var c = (Lift) p.getVehicle();
    require(c.span() == 5, "width");
    tick(c, 110);
    require(p.blockPosition().equals(b.above()), "large arrival");
    require(Lift.dispatch(l, b, a, p, Action.CABIN3) == null, "3 cabin");
    tick((Lift) p.getVehicle(), 110);
    var src = put(l, a.west(), FREIGHT_PLATFORM, Direction.EAST);
    var dst = put(l, b.west(), FREIGHT_PLATFORM, Direction.EAST);
    if (create) {
      l.setBlock(a.below(), block("descent:lift_winch").defaultBlockState(), 3);
      l.setBlock(
          a.below(2),
          block("create:creative_motor")
              .defaultBlockState()
              .setValue(BlockStateProperties.FACING, Direction.UP),
          3);
      for (int i = 0; i < 24; i++) l.tick(() -> false);
    }
    for (int i = 0; i < 9; i++) src.port.insertItem(i, new ItemStack(Items.IRON_INGOT, 64), false);
    require(Lift.dispatch(l, a, b, p, Action.BULK5) == null, "bulk");
    tick(car(l, a), 210);
    for (int i = 0; i < 9; i++)
      require(
          src.port.getStackInSlot(i).isEmpty() && dst.port.getStackInSlot(i).getCount() == 64,
          "bulk move " + i);
    System.out.println("PROBE 3x3, 5x5, corner checks and 576 items");
  }

  static void district(ServerLevel l, ServerPlayer p, BlockPos center, int i, boolean create) {
    var rail = center.offset(0, 1, -16);
    for (int d = -64; d <= 64; d++) {
      var at = rail.east(d);
      if (d >= 36 && d <= 38) {
        require(l.getBlockState(at).is(Blocks.CRACKED_DEEPSLATE_BRICKS), "ruin");
        continue;
      }
      require(
          l.getBlockState(at).is(Blocks.RAIL)
              && l.isEmptyBlock(at.above())
              && l.isEmptyBlock(at.above(2)),
          "broken rail "
              + d
              + " "
              + l.getBlockState(at)
              + " "
              + l.getBlockState(at.above())
              + " at "
              + at
              + " overhead "
              + l.getBlockState(at.above(2)));
      if (create)
        require(
            l.getBlockState(at.south()).is(block("create:track")),
            "Create siding " + d + " " + l.getBlockState(at.south()));
    }
    for (int x : new int[] {-64, 0, 1, 64})
      require(l.getBlockState(rail.east(x).above(3)).is(Industry.block(DEPOT)), "station");
    if (create) {
      var at = rail.east(3).south(4);
      var station = l.getBlockEntity(at);
      require(
          station != null && l.getBlockState(at).is(block("create:track_station")),
          "native station");
      try {
        var point = station.getClass().getField("edgePoint").get(station);
        require(
            at.north(3).equals(point.getClass().getMethod("getGlobalPosition").invoke(point)),
            "target " + point.getClass().getMethod("getGlobalPosition").invoke(point));
      } catch (ReflectiveOperationException ex) {
        throw new AssertionError(ex);
      }
    }
    if (i != 0) return;
    var pos = center.offset(5, 1, -1);
    var cp = new net.minecraft.world.level.ChunkPos(center.east(10));
    boolean forced = l.setChunkForced(cp.x, cp.z, true);
    try {
      var chunks = l.getChunkSource();
      long limit = System.nanoTime() + 30000000000L;
      while (!chunks.isPositionTicking(cp.toLong())) {
        require(System.nanoTime() < limit, "builder chunk");
        if (!chunks.pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(100000L);
      }
      for (int t = 0; t < 5; t++) l.tick(() -> false);
      p.setPos(Vec3.atBottomCenterOf(pos.west()));
      var w = (Industry.Works) l.getBlockEntity(pos);
      l.getBlockState(pos).useWithoutItem(l, p, hit(pos));
      w.port.insertItem(0, new ItemStack(Items.STONE_BRICKS, 48), false);
      w.port.insertItem(1, new ItemStack(Items.IRON_INGOT, 12), false);
      w.port.insertItem(2, new ItemStack(Items.BREAD, 18), false);
      boolean added = !l.players().contains(p) && l.players().add(p);
      try {
        for (int t = 0; t < 15; t++) advance(l, pos);
        var tag = w.saveCustomOnly(l.registryAccess());
        require(
            tag.getInt("Depth") == 3 && Journal.read(p).getBoolean("builder"),
            "construction " + tag.getString("Status"));
        require(
            l.getBlockState(pos.east(2)).is(Industry.block(WAREHOUSE))
                && l.getBlockState(pos.east(8)).is(Industry.block(INDUSTRIAL_SMELTER)),
            "projects");
        var vendor = Guild.person(8).create(l);
        vendor.settle(center.above());
        vendor.moveTo(center.above(), 0, 0);
        p.setShiftKeyDown(false);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        vendor.mobInteract(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        require(vendor.getOffers().get(1).getCostA().getCount() == 1, "development discount");
        p.closeContainer();
      } finally {
        if (added) l.players().remove(p);
      }
    } finally {
      if (forced) l.setChunkForced(cp.x, cp.z, false);
    }
    var boss = Raiders.foe(7).create(l);
    require(boss.boss() && boss.getMaxHealth() == 360 && boss.phase() == 1, "colossus");
    boss.setHealth(100);
    require(boss.phase() == 3, "colossus rage");
    System.out.println("PROBE line, factory, construction, growth, trade discount and colossus");
  }
}
