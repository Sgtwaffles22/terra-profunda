package testmod;

import static testmod.Probe.require;

import descent.api.NetherRegion;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.material.*;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;

final class MechanicsProbe {
  static void arena(ServerLevel level, BlockPos p) {
    for (var b : BlockPos.betweenClosed(p.offset(-6, -1, -6), p.offset(6, 3, 6)))
      level.setBlock(
          b, (b.getY() < p.getY() ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState(), 2);
  }

  static BlockHitResult hit(BlockPos p) {
    return new BlockHitResult(p.getCenter(), Direction.UP, p, false);
  }

  static void use(ServerLevel level, ServerPlayer player, BlockPos p) {
    level.getBlockState(p).useWithoutItem(level, player, hit(p));
  }

  static void check(ServerLevel level, ServerPlayer player) {
    int top = descent.Depth.netherTop(level);
    for (int y : new int[] {top + 1, top}) {
      boolean hot = y <= top;
      BlockPos p = new BlockPos(40, y, 40);
      arena(level, p);
      require(NetherRegion.mechanicsAt(level, p).ultraWarm() == hot, "heat " + y);
      level.setBlock(p, Blocks.WET_SPONGE.defaultBlockState(), 3);
      require(level.getBlockState(p).is(hot ? Blocks.SPONGE : Blocks.WET_SPONGE), "sponge " + y);
      level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
      level.setBlock(p, Blocks.ICE.defaultBlockState(), 3);
      level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
      Blocks.ICE.playerDestroy(
          level,
          player,
          p,
          Blocks.ICE.defaultBlockState(),
          null,
          new ItemStack(Items.IRON_PICKAXE));
      require(level.getBlockState(p).is(hot ? Blocks.AIR : Blocks.WATER), "broken ice " + y);
      level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
      var water = new FluidStack(Fluids.WATER, 1000);
      require(
          Fluids.WATER.getFluidType().isVaporizedOnPlacement(level, p, water) == hot,
          "NeoForge water " + y);
      var bucket = (BucketItem) Items.WATER_BUCKET;
      require(bucket.emptyContents(player, level, p, null, new ItemStack(bucket)), "bucket use");
      require(level.getBlockState(p).is(hot ? Blocks.AIR : Blocks.WATER), "bucket " + y);
      level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
      level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
      require(level.getBlockState(p).is(hot ? Blocks.AIR : Blocks.WATER), "machine placement " + y);
      level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
      if (ModList.get().isLoaded("create")) pipe(level, p, hot);
      arena(level, p);
      level.setBlock(p, Blocks.LAVA.defaultBlockState(), 3);
      var ticks = (LevelChunkTicks<Fluid>) level.getChunkAt(p).getFluidTicks();
      long delay =
          ticks
                  .getAll()
                  .filter(t -> t.pos().equals(p) && t.type() == Fluids.LAVA)
                  .findFirst()
                  .orElseThrow()
                  .triggerTick()
              - level.getGameTime();
      require(delay == (hot ? 10 : 30), "lava delay " + delay);
      level.getFluidState(p).tick(level, p);
      require(
          level.getFluidState(p.east()).getAmount() == (hot ? 7 : 6),
          "lava strength " + y + " " + level.getFluidState(p.east()));
      require(((LavaFluid) Fluids.LAVA).getSlopeFindDistance(level) == 2, "leaked lava context");
      System.out.println(
          "PROBE water, lava Y "
              + y
              + " delay "
              + delay
              + " strength "
              + level.getFluidState(p.east()).getAmount());
      arena(level, p);
      var foot =
          Blocks.RED_BED
              .defaultBlockState()
              .setValue(BedBlock.FACING, Direction.EAST)
              .setValue(BedBlock.PART, BedPart.FOOT);
      level.setBlock(p, foot, 18);
      level.setBlock(p.east(), foot.setValue(BedBlock.PART, BedPart.HEAD), 18);
      player.setRespawnPosition(Level.OVERWORLD, p.east(), 0, false, false);
      var bedRespawn =
          player.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
      require(bedRespawn.missingRespawnBlock() == hot, "bed respawn " + y);
      use(level, player, p);
      require(
          level.getBlockState(p).is(Blocks.RED_BED) != hot
              && level.getBlockState(p.east()).is(Blocks.RED_BED) != hot,
          "bed use " + y);
      arena(level, p);
      level.setBlock(p, Blocks.RESPAWN_ANCHOR.defaultBlockState(), 3);
      use(level, player, p);
      require(level.getBlockState(p).is(Blocks.RESPAWN_ANCHOR), "uncharged anchor");
      level
          .getBlockState(p)
          .useItemOn(
              new ItemStack(Items.GLOWSTONE), level, player, InteractionHand.MAIN_HAND, hit(p));
      require(
          level.getBlockState(p).getValue(RespawnAnchorBlock.CHARGE) == 1, "glowstone charging");
      use(level, player, p);
      require(level.getBlockState(p).is(Blocks.RESPAWN_ANCHOR) == hot, "anchor use " + y);
      if (hot) {
        require(
            p.equals(player.getRespawnPosition())
                && player.getRespawnDimension() == Level.OVERWORLD,
            "physical anchor level");
        var preview =
            player.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
        require(
            !preview.missingRespawnBlock()
                && level.getBlockState(p).getValue(RespawnAnchorBlock.CHARGE) == 1,
            "preview consumed charge");
        var result =
            player.findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING);
        require(
            !result.missingRespawnBlock()
                && result.newLevel() == level
                && result.pos().distanceTo(p.getCenter()) < 3,
            "anchor respawn");
        require(
            level.getBlockState(p).getValue(RespawnAnchorBlock.CHARGE) == 0, "anchor consumption");
        require(
            player
                .findRespawnPositionAndUseSpawnBlock(false, DimensionTransition.DO_NOTHING)
                .missingRespawnBlock(),
            "empty anchor");
      }
      System.out.println("PROBE bed and anchor Y " + y);
    }
    for (int y : new int[] {top + 10, top - 50}) {
      var start = new BlockPos(41, y, 35);
      for (int x = -1; x <= 9; x++) {
        var pos = start.east(x);
        level.setBlock(pos.below(), Blocks.OBSIDIAN.defaultBlockState(), 2);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(pos.north(), Blocks.OBSIDIAN.defaultBlockState(), 2);
        level.setBlock(pos.south(), Blocks.OBSIDIAN.defaultBlockState(), 2);
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 2);
      }
      level.setBlock(start.west(), Blocks.OBSIDIAN.defaultBlockState(), 2);
      level.setBlock(start, Blocks.LAVA.defaultBlockState(), 3);
      int reach = 0;
      for (int x = 0; x <= 8; x++) {
        var pos = start.east(x);
        if (level.getFluidState(pos).isEmpty()) break;
        reach = x;
        level.getFluidState(pos).tick(level, pos);
      }
      require(reach == (y <= top ? 7 : 3), "lava reach " + y + " " + reach);
      System.out.println("PROBE horizontal lava reached " + reach + " blocks at Y " + y);
    }
    var p = new BlockPos(56, top + 1, 56);
    arena(level, p);
    level.setBlock(p.below(), Blocks.AIR.defaultBlockState(), 3);
    level.setBlock(p, Blocks.WATER.defaultBlockState(), 3);
    level.getFluidState(p).tick(level, p);
    require(
        level.getBlockState(p.below()).isAir() && level.getBlockState(p).is(Blocks.WATER),
        "water crossed boundary");
  }

  static void pipe(ServerLevel level, BlockPos p, boolean hot) {
    try {
      var face = Class.forName("net.createmod.catnip.math.BlockFace");
      var type = Class.forName("com.simibubi.create.content.fluids.OpenEndedPipe");
      var pipe =
          type.getConstructor(face)
              .newInstance(
                  face.getConstructor(BlockPos.class, Direction.class)
                      .newInstance(p.above(), Direction.DOWN));
      type.getMethod(
              "manageSource", Level.class, net.minecraft.world.level.block.entity.BlockEntity.class)
          .invoke(pipe, level, null);
      var put = type.getDeclaredMethod("provideFluidToSpace", FluidStack.class, boolean.class);
      put.setAccessible(true);
      require(
          (boolean) put.invoke(pipe, new FluidStack(Fluids.WATER, 1000), false),
          "Create outlet rejected water");
      require(
          level.getBlockState(p).is(hot ? Blocks.AIR : Blocks.WATER), "Create outlet wrong side");
      level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
      var pulley =
          net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
              net.minecraft.resources.ResourceLocation.parse("create:hose_pulley"));
      var top = p.above(2);
      level.setBlock(top, pulley.defaultBlockState(), 3);
      var machine = level.getBlockEntity(top);
      var field = machine.getClass().getDeclaredField("filler");
      field.setAccessible(true);
      var filler = field.get(machine);
      var deposit =
          filler.getClass().getMethod("tryDeposit", Fluid.class, BlockPos.class, boolean.class);
      boolean filled = false;
      for (int i = 0; i < 4 && !filled; i++)
        filled = (boolean) deposit.invoke(filler, Fluids.WATER, p, false);
      require(
          filled && level.getBlockState(p).is(hot ? Blocks.AIR : Blocks.WATER), "hose outlet " + p);
      level.setBlock(top, Blocks.AIR.defaultBlockState(), 3);
      System.out.println("PROBE Create hose pulley Y " + p.getY());
      System.out.println("PROBE Create pipe outlet Y " + p.getY());
    } catch (ReflectiveOperationException ex) {
      throw new AssertionError(ex);
    }
  }
}
