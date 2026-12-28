package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.placement.*;

final class GuildProbe {
  static void mill(ServerLevel l, BlockPos source) {
    // Rebuild the generated module inside the active spawn chunk so every block entity ticks.
    var pos = new BlockPos(7, -517, 7);
    boolean forced = l.setChunkForced(0, 0, true);
    try {
      for (var offset : BlockPos.betweenClosed(-3, -1, -4, 3, 6, 4))
        l.setBlock(pos.offset(offset), l.getBlockState(source.offset(offset)), 2);
      l.scheduleTick(pos.west().north(2), net.minecraft.world.level.material.Fluids.WATER, 2);
      l.scheduleTick(pos, l.getBlockState(pos).getBlock(), 20);
      var input = (net.minecraft.world.Container) l.getBlockEntity(pos.above(4));
      var output = (net.minecraft.world.Container) l.getBlockEntity(pos.east());
      var ore = BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:verdite_ore"));
      var shard = BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:verdite_shard"));
      input.setItem(0, new ItemStack(ore));
      for (int i = 0; i < 360 && output.countItem(shard) < 2; i++) l.tick(() -> false);
      require(output.countItem(shard) == 2, "mill output");
      System.out.println("PROBE waterwheel, input, milling and automatic output");
    } finally {
      if (forced) l.setChunkForced(0, 0, false);
    }
  }

  static void check(ServerLevel l, ServerPlayer player) {
    boolean create = net.neoforged.fml.ModList.get().isLoaded("create");
    BlockPos office = null;
    for (int i = 0; i < 6; i++) {
      System.out.println("PROBE testing district " + i);
      var name = Settlement.NAMES.get(i);
      var id = ResourceLocation.parse("descent:" + name);
      var type = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
      var rule =
          (RandomSpreadStructurePlacement)
              l.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id).placement();
      BlockPos center = null;
      for (int n = 0; n < 8; n++) {
        var cp = rule.getPotentialStructureChunk(l.getSeed(), rule.spacing() * n, 0);
        var start =
            l.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(type);
        if (start == null || !start.isValid()) continue;
        var ctx = StructurePieceSerializationContext.fromLevel(l);
        var saved = StructureStart.loadStaticStart(ctx, start.createTag(ctx, cp), l.getSeed());
        var box = start.getBoundingBox();
        require(saved != null && saved.getBoundingBox().equals(box), "reload " + name);
        center = box.getCenter().atY(box.minY() + 15);
        break;
      }
      require(center != null, "missing " + name);
      RailProbe.district(l, player, center, i, create);
      require(
          l.getBlockState(center.offset(-2, 1, -11)).is(Industry.block(Industry.Kind.WORKSHOP)),
          "factory " + name);
      l.getChunkAt(center);
      player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(center.above()));
      player.tickCount = 1000 - Math.floorMod(player.getId(), 20);
      GuideProbe.tick(player);
      require(
          Journal.read(player).contains("town." + center.above().asLong()),
          "town not recorded "
              + name
              + " "
              + Journal.read(player)
              + " expected "
              + center.above().asLong());
      if (i == 0) office = center.offset(-2, 1, -11);
      if (i == 1) IndustryProbe.contracts(l, player, office, center.offset(-2, 1, -11));
      var lamp =
          BuiltInRegistries.BLOCK.get(ResourceLocation.parse("descent:" + name + "_lantern"));
      require(l.getBlockState(center.offset(4, 5, -4)).is(lamp), "landmark " + name + " " + center);
      require(
          l.getBlockState(center.offset(0, 6, 14)).getBlock() instanceof LiftStation,
          "balcony " + name);
      require(l.getBlockState(center.offset(-12, 1, 10)).is(Blocks.CHEST), "loot " + name);
      require(l.getBlockState(center.offset(0, 1, -16)).is(Blocks.RAIL), "rail " + name);
      if (i == 2)
        require(
            l.getBlockState(center.offset(0, -15, 14)).getBlock() instanceof LiftStation, "arena");
      if (i < 4 && create)
        require(
            l.getBlockState(center.offset(-10, 3, -10))
                .is(BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:millstone"))),
            "workshop " + name);
      if (i == 0) {
        var chart =
            new ItemStack(
                BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:survey_chart")));
        player.setPos(center.getX(), 5, center.getZ());
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, chart);
        var map = chart.use(l, player, InteractionHand.MAIN_HAND).getObject();
        require(
            map.is(Items.FILLED_MAP)
                && map.getHoverName().getString().contains("" + (center.getY() + 1)),
            "survey map");
      }
      if (create && i == 0) mill(l, center.offset(-10, 1, -10));
      l.getChunkAt(center.offset(11, 2, -10));
      var eng = Guild.person(1).create(l);
      eng.settle(center.above());
      player.setPos(center.getX() + 3, center.getY() + 1, center.getZ());
      player.setShiftKeyDown(true);
      player.setItemInHand(
          InteractionHand.MAIN_HAND,
          new ItemStack(
              BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:deepsteel_ingot"))));
      eng.mobInteract(player, InteractionHand.MAIN_HAND);
      require(
          eng.reputation(player) == 7,
          "repair "
              + name
              + " "
              + eng.reputation(player)
              + " "
              + l.getBlockState(center.offset(11, 2, -10))
              + " "
              + player.getMainHandItem());
      player.setShiftKeyDown(false);
      System.out.println("PROBE settlement " + name + " " + center);
    }
    var home = new BlockPos(53, -900, 53);
    player.setPos(53, -900, 53);
    for (int i = 0; i < 14; i++) {
      var c = Guild.person(i).create(l);
      c.settle(home);
      c.moveTo(home, 0, 0);
      require(c.job() == i && c.getOffers().size() == 6, "stock " + i);
      for (var deal : c.getOffers())
        require(!deal.getResult().isEmpty() && !deal.getCostA().isEmpty(), "invalid offer");
      var offer = c.getOffers().getFirst();
      var payment = offer.getCostA().copy();
      require(offer.take(payment, ItemStack.EMPTY) && payment.isEmpty(), "payment");
      c.setTradingPlayer(player);
      c.notifyTrade(offer);
      c.setTradingPlayer(null);
      var tag = new CompoundTag();
      c.addAdditionalSaveData(tag);
      var back = Guild.person(i).create(l);
      back.readAdditionalSaveData(tag);
      require(
          back.getOffers().getFirst().getUses() == 1 && back.home().equals(home),
          "offer persistence");
      if (i == 0) {
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_IRON, 8));
        c.mobInteract(player, InteractionHand.MAIN_HAND);
        require(c.reputation(player) == 5, "mining reward");
        player.setShiftKeyDown(false);
        c.mobInteract(player, InteractionHand.MAIN_HAND);
        require(
            c.getOffers().size() == 5
                && player.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu,
            "tier 2");
        player.closeContainer();
      }
    }
    var chief = Raiders.foe(3).create(l);
    chief.setPos(53, -899, 54);
    require(chief.plates() == 3 && chief.phase() == 1, "sovereign");
    for (int i = 0; i < 3; i++) {
      chief.invulnerableTime = 0;
      chief.hurt(l.damageSources().magic(), i == 0 ? 95 : 65);
      require(chief.plates() == 2 - i, "plates " + i + " " + chief.getHealth());
    }
    require(chief.phase() == 3, "phase");
    System.out.println(
        "PROBE 84 trades, payments, restorable stock, trust, contracts, three boss phases");
  }
}
