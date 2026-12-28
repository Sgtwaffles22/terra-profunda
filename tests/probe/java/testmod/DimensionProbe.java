package testmod;

import static testmod.Probe.require;

import descent.Gates;
import descent.api.NetherRegion;
import java.util.*;
import net.minecraft.advancements.critereon.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.*;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.level.storage.loot.predicates.LocationCheck;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;

final class DimensionProbe {
  static void check(ServerLevel level) {
    var nether = LocationPredicate.Builder.inDimension(Level.NETHER).build();
    var surface = LocationPredicate.Builder.inDimension(Level.OVERWORLD).build();
    var bounds =
        LocationPredicate.Builder.inDimension(Level.NETHER)
            .setY(MinMaxBounds.Doubles.atMost(-1500))
            .build();
    var loot =
        LocationCheck.checkLocation(LocationPredicate.Builder.inDimension(Level.NETHER)).build();
    for (int y = level.getMinBuildHeight() - 1; y < 320; y++) {
      boolean expected = y >= level.getMinBuildHeight() && y <= -1000;
      var pos = new BlockPos(8, y, 8);
      require(NetherRegion.isNether(level, pos) == expected, "region " + y);
      require(nether.matches(level, 8, y + 0.999, 8) == expected, "nether " + y);
      require(surface.matches(level, 8, y, 8) != expected, "surface " + y);
      require(bounds.matches(level, 8, y, 8) == (expected && y <= -1500), "bounds " + y);
      var params =
          new LootParams.Builder(level)
              .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
              .create(LootContextParamSets.CHEST);
      require(
          loot.test(new LootContext.Builder(params).create(Optional.empty())) == expected,
          "loot " + y);
    }
    require(level.dimension() == Level.OVERWORLD, "modified world identity");
    var real = level.getServer().getLevel(Level.NETHER);
    require(
        real != null
            && nether.matches(real, 0, 70, 0)
            && NetherRegion.isNether(real, BlockPos.ZERO),
        "original Nether");
    require(
        !nether.matches(level.getServer().getLevel(Level.END), 0, -1200, 0),
        "End classified as Nether");
    for (String name : List.of("crimson_rift", "soul_catacombs", "cinder_sea", "rime_vaults")) {
      var key = ResourceKey.create(Registries.BIOME, ResourceLocation.parse("descent:" + name));
      var biome = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(key);
      boolean expected = !name.equals("rime_vaults");
      require(
          biome.is(BiomeTags.IS_NETHER) == expected && biome.is(Tags.Biomes.IS_NETHER) == expected,
          "tags " + name);
    }
    System.out.println("PROBE local dimension + loot Y -2001..319, tags, original Nether and End");
  }

  static boolean earned(ServerPlayer p, String id) {
    var entry = p.serverLevel().getServer().getAdvancements().get(ResourceLocation.parse(id));
    return entry != null && p.getAdvancements().getOrStartProgress(entry).isDone();
  }

  static void crossings(ServerPlayer p, ServerPlayer friend) {
    var level = p.serverLevel();
    require(
        earned(p, "descentprobe:enter")
            && !earned(p, "descentprobe:exit")
            && !earned(friend, "descentprobe:enter"),
        "entry");
    if (ModList.get().isLoaded("netherdepthsupgrade")) {
      require(earned(p, "netherdepthsupgrade:main/root"), "Nether Depths Upgrade advancement");
      try {
        fishing(level, p);
      } catch (ReflectiveOperationException ex) {
        throw new AssertionError(ex);
      }
    }
    if (ModList.get().isLoaded("repurposed_structures")) fire(level);
    var entry =
        level.getServer().getAdvancements().get(ResourceLocation.parse("descentprobe:enter"));
    p.getAdvancements().revoke(entry, "cross");
    Gates.tick(p);
    require(!earned(p, "descentprobe:enter"), "repeated entry");
    p.setPos(8, -999, 8);
    Gates.tick(p);
    require(earned(p, "descentprobe:exit"), "no exit");
    p.setPos(8, -999.5, 8);
    Gates.tick(p);
    require(earned(p, "descentprobe:enter"), "no re-entry");
    System.out.println("PROBE entry, exit, re-entry, no duplicate or shared advancement");
  }

  private static void fishing(ServerLevel level, ServerPlayer player)
      throws ReflectiveOperationException {
    var type =
        Class.forName("com.scouter.netherdepthsupgrade.entity.entities.LavaFishingBobberEntity");
    var bobber =
        (Entity)
            type.getConstructor(Player.class, Level.class, int.class, int.class)
                .newInstance(player, level, 0, 0);
    var select = type.getDeclaredMethod("getFishingLootTable", ServerLevel.class);
    select.setAccessible(true);
    for (int y : new int[] {-999, -1000, -1800, -1500}) {
      var pos = new BlockPos(11, y, 11);
      var original = level.getBlockState(pos);
      level.setBlock(pos, (y == -1500 ? Blocks.AIR : Blocks.LAVA).defaultBlockState(), 2);
      bobber.setPos(11, y + 0.5, 11);
      String name = y == -1500 ? "failed" : y == -999 ? "lava" : "nether";
      var id = ResourceLocation.parse("netherdepthsupgrade:gameplay/" + name + "_fishing");
      var table =
          level
              .getServer()
              .reloadableRegistries()
              .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
      require(table != LootTable.EMPTY && select.invoke(bobber, level) == table, "bobber " + id);
      level.setBlock(pos, original, 2);
    }
    bobber.discard();
    System.out.println(
        "PROBE Nether Depths Upgrade advancement and lava, Nether and failed fishing loot");
  }

  private static void fire(ServerLevel level) {
    var feature =
        level
            .registryAccess()
            .registryOrThrow(Registries.CONFIGURED_FEATURE)
            .get(ResourceLocation.parse("repurposed_structures:decor/nether_mineshaft_fire"));
    for (int y : new int[] {80, -1500}) {
      var center = new BlockPos(24, y, 24);
      // The probe pack makes gold blocks burn indefinitely only in the Nether.
      for (var pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, -1, 3))) {
        level.setBlock(pos.below(), Blocks.GOLD_BLOCK.defaultBlockState(), 2);
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
      }
      feature.place(level, level.getChunkSource().getGenerator(), RandomSource.create(7), center);
      boolean lit =
          BlockPos.betweenClosedStream(center.offset(-3, -1, -3), center.offset(3, -1, 3))
              .anyMatch(pos -> level.getBlockState(pos).is(Blocks.FIRE));
      require(lit == (y < 0), "structure fire " + y);
    }
    System.out.println("PROBE Repurposed Structures fire tag above and below");
  }
}
