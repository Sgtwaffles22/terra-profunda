package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;

final class ExpeditionProbe {
  private static void checkWarning(Denizens.Keeper boss, ServerPlayer player) {
    try {
      var step = Denizens.Keeper.class.getDeclaredMethod("customServerAiStep");
      step.setAccessible(true);
      for (int windup : new int[] {88, 52}) {
        boss.setTarget(player);
        for (int i = 1; i < windup; i++) step.invoke(boss);
        require(boss.waveTime(0) < 0, "early boss warning");
        step.invoke(boss);
        require(boss.waveTime(.5f) == .5f, "missing synchronized warning");
        boss.setTarget(null);
        step.invoke(boss);
        require(boss.waveTime(0) < 0, "attack animation not cancelled");
        boss.setHealth(boss.getMaxHealth() * .4f);
      }
    } catch (ReflectiveOperationException failure) {
      throw new AssertionError(failure);
    }
  }

  static void check(ServerLevel l, ServerPlayer p) {
    var gen = l.getChunkSource().getGenerator();
    var climate = l.getChunkSource().randomState().sampler();
    var expected =
        java.util.Map.of(
            "fungal_depths",
            new int[] {-400, -100},
            "crystal_caverns",
            new int[] {-600, -250},
            "subterranean_lakes",
            new int[] {-700, -300},
            "forgotten_forest",
            new int[] {-800, -450},
            "frozen_abyss",
            new int[] {-900, -600},
            "magma_fissures",
            new int[] {-999, -800});
    var seen = new java.util.HashSet<String>();
    for (int x = -140; x <= 140; x += 9)
      for (int z = -90; z <= 90; z += 12)
        for (int y = -992; y <= -72; y += 12) {
          String id =
              gen.getBiomeSource()
                  .getNoiseBiome(x, y / 4, z, climate)
                  .unwrapKey()
                  .orElseThrow()
                  .location()
                  .getPath();
          int[] range = expected.get(id);
          if (range != null) require(y >= range[0] && y <= range[1], "depth " + id);
          seen.add(id);
        }
    require(seen.containsAll(expected.keySet()), "missing caves " + seen);
    if (l.registryAccess()
        .registryOrThrow(Registries.BIOME)
        .containsKey(ResourceLocation.parse("descentprobe:grotto")))
      require(seen.contains("grotto"), "tagged cave missing");
    System.out.println("PROBE caves " + seen);
    int lights = 0, ribs = 0, tips = 0, sea = 0;
    for (int cx = -1; cx < 2; cx++)
      for (int cz = -1; cz < 2; cz++) {
        var c = l.getChunk(cx, cz);
        for (int x = 0; x < 16; x++)
          for (int z = 0; z < 16; z++) {
            for (int y = -1952; y < -1000; y++) {
              var block = c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z);
              if (y == -1952 && block.is(Blocks.LAVA)) sea++;
              if (y > -1320 && block.is(Blocks.NETHER_WART_BLOCK)) lights++;
              if (y <= -1320 && y > -1660 && block.is(Blocks.BONE_BLOCK)) ribs++;
              if (y <= -1660 && block.is(Blocks.MAGMA_BLOCK)) tips++;
            }
          }
      }
    System.out.println(
        "PROBE expedition Nether tendrils, ribs, magma, lava "
            + lights
            + " "
            + ribs
            + " "
            + tips
            + " "
            + sea);
    require(lights > 0 && ribs > 0 && tips > 0 && sea > 0, "missing deep decorations");
    var connection = p.connection;
    p =
        new ServerPlayer(
            l.getServer(),
            l,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Rider"),
            ClientInformation.createDefault());
    p.connection = connection;
    java.util.function.Function<String, net.minecraft.world.item.ItemStack> kit =
        name ->
            new net.minecraft.world.item.ItemStack(
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:" + name)));
    for (String item :
        new String[] {
          "lift_station",
          "lift_panel",
          "freight_dock",
          "deepsteel_ingot",
          "foreman_pick",
          "cinder_blade",
          "descent_boots",
          "resonance_bell"
        }) {
      require(
          !kit.apply(item).isEmpty()
              && l.getRecipeManager().byKey(ResourceLocation.parse("descent:" + item)).isPresent(),
          "missing recipe " + item);
    }
    var pick = kit.apply("foreman_pick");
    require(pick.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "wrong tier");
    pick.getItem()
        .mineBlock(pick, l, Blocks.DEEPSLATE.defaultBlockState(), new BlockPos(55, -655, 55), p);
    require(p.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED), "no haste");
    var target = Denizens.WEAVER.get().create(l);
    var blade = kit.apply("cinder_blade");
    blade.getItem().hurtEnemy(blade, target, p);
    require(target.isOnFire(), "blade");
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, kit.apply("descent_boots"));
    var fall = new net.neoforged.neoforge.event.entity.living.LivingFallEvent(p, 13, 1);
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(fall);
    require(fall.getDistance() == 5, "fall reduction");
    System.out.println(
        "PROBE expedition recipes, equipment effects, tools and boot fall reduction");
    l.setChunkForced(3, 3, true);
    var chunks = l.getChunkSource();
    long deadline = System.nanoTime() + 30_000_000_000L;
    while (!l.isPositionEntityTicking(new BlockPos(56, -790, 55))) {
      require(System.nanoTime() < deadline, "test chamber not ticking");
      if (!l.getServer().pollTask() && !chunks.pollTask())
        java.util.concurrent.locks.LockSupport.parkNanos(100000L);
    }
    l.tick(() -> false);
    var bell = BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:resonance_bell"));
    var stack = new net.minecraft.world.item.ItemStack(bell, 3);
    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
    for (int y : new int[] {-210, -790, -1710}) {
      BlockPos altar = new BlockPos(56, y, 55);
      MechanicsProbe.arena(l, altar);
      l.setBlock(altar, Blocks.CHISELED_DEEPSLATE.defaultBlockState(), 2);
      p.setPos(Vec3.atBottomCenterOf(altar.east(2)));
      var ctx =
          new net.minecraft.world.item.context.UseOnContext(
              p, net.minecraft.world.InteractionHand.MAIN_HAND, MechanicsProbe.hit(altar));
      var result = bell.useOn(ctx);
      if (y == -210) {
        require(!result.consumesAction() && stack.getCount() == 3, "bell wasted");
        continue;
      }
      var group =
          l.getEntitiesOfClass(
              Denizens.Keeper.class, new net.minecraft.world.phys.AABB(altar).inflate(5));
      require(
          result.consumesAction() && group.size() == 1,
          "summon " + group.size() + " " + y + " " + result + " " + l.getDifficulty());
      var boss = group.getFirst();
      require(
          boss.getMaxHealth() == (y < -1000 ? 175 : 110) && boss.getTarget() == p, "boss stats");
      require(!bell.useOn(ctx).consumesAction(), "duplicate boss");
      checkWarning(boss, p);
      var loot = l.getServer().reloadableRegistries().getLootTable(boss.getLootTable());
      require(loot != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "missing boss loot");
      boss.discard();
    }
    require(stack.getCount() == 1, "bell consumption");
    System.out.println(
        "PROBE expedition two bosses, two-phase warnings, depth lock, duplicate prevention and"
            + " loot");
    BlockPos bottom = new BlockPos(53, -1030, 53), top = bottom.above(60);
    var station =
        BuiltInRegistries.BLOCK
            .get(ResourceLocation.parse("descent:lift_station"))
            .defaultBlockState()
            .setValue(LiftStation.FACING, Direction.EAST);
    for (int i = 0; i < 64; i++) {
      l.setBlock(bottom.above(i), Blocks.AIR.defaultBlockState(), 2);
      l.setBlock(bottom.above(i).east(), Blocks.AIR.defaultBlockState(), 2);
    }
    for (var b : new BlockPos[] {bottom, top, top.above(3)}) l.setBlock(b, station, 2);
    p.setPos(Vec3.atBottomCenterOf(bottom.above()));
    require("missing".equals(Lift.board(p, bottom, -1)), "lift end of line");
    var obstruction = bottom.above(30).east();
    l.setBlock(obstruction, Blocks.STONE.defaultBlockState(), 2);
    require("blocked".equals(Lift.board(p, bottom, 1)), "lift through solid");
    l.setBlock(obstruction, Blocks.AIR.defaultBlockState(), 2);
    for (int trip = 0; trip < 4; trip++) {
      int dir = trip == 3 ? -1 : 1;
      String status = Lift.board(p, dir == 1 ? bottom : top, dir);
      require(status == null, "boarding " + trip + " " + status + " " + p.position());
      Lift lift = (Lift) p.getVehicle();
      require(lift != null, "no car");
      for (int i = 0; i < 150 && p.isPassenger(); i++) {
        double old = lift.getY();
        if (i == 15 && trip == 0) l.setBlock(obstruction, Blocks.STONE.defaultBlockState(), 2);
        if (i == 15 && trip == 1) p.stopRiding();
        lift.tickCount++;
        lift.tick();
        require(Math.abs(lift.getY() - old) <= .601, "lift skipped shaft");
        if (p.isPassenger())
          require(
              Math.abs(p.getY() - lift.getY() - .25) < .01,
              "rider height " + (p.getY() - lift.getY()));
      }
      require(
          !p.isPassenger()
              && lift.isRemoved()
              && p.blockPosition().equals((trip == 2 ? top : bottom).above()),
          "bad landing " + trip + " " + p.position());
      l.setBlock(obstruction, Blocks.AIR.defaultBlockState(), 2);
    }
    var base = bottom.atY(-1980);
    var high = bottom.atY(-84);
    for (int y = base.getY(); y <= high.getY() + 2; y++) {
      l.setBlock(base.atY(y).east(), Blocks.AIR.defaultBlockState(), 2);
    }
    for (var stop : new BlockPos[] {bottom, top, top.above(3)})
      l.setBlock(stop, Blocks.AIR.defaultBlockState(), 2);
    for (var stop : new BlockPos[] {base, high}) {
      l.setBlock(stop, station, 2);
      l.setBlock(stop.above(), Blocks.AIR.defaultBlockState(), 2);
      l.setBlock(stop.above(2), Blocks.AIR.defaultBlockState(), 2);
    }
    p.setPos(Vec3.atBottomCenterOf(high.above()));
    p.setItemInHand(
        net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
    var visitor = Denizens.WEAVER.get().create(l);
    visitor.moveTo(base.above(), 0, 0);
    require(l.addFreshEntity(visitor), "test visitor");
    require("busy".equals(Lift.board(p, high, -1)), "occupied landing");
    visitor.discard();
    var down =
        new net.minecraft.world.phys.BlockHitResult(
            high.getCenter().add(.25, .5, 0), Direction.UP, high, false);
    station.useWithoutItem(l, p, down);
    require(p.getVehicle() instanceof Lift, "station interaction");
    var car = (Lift) p.getVehicle();
    boolean entered = false;
    for (int i = 0; i < 3400 && p.isPassenger(); i++) {
      car.tickCount++;
      car.tick();
      if (p.getBlockY() == -1000) entered = true;
    }
    require(
        entered && !p.isPassenger() && p.blockPosition().equals(base.above()), "long lift trip");
    System.out.println(
        "PROBE physical lift 1896-block trip through Y -1000, occupancy and right-click");
    LiftProbe.check(l, p);
    GuildProbe.check(l, p);
    WildProbe.check(l, p);
    VaultProbe.check(l, p);
    l.setChunkForced(3, 3, false);
    System.out.println("PROBE physical lift ascent, descent, obstruction, abort, nearest landing");
  }
}
