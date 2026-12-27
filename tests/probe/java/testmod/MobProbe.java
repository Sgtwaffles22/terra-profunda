package testmod;

import static testmod.Probe.require;

import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.EventHooks;

final class MobProbe {
  private static final String CRIMSON = "endermanoverhaul:crimson_forest_enderman";

  private static String id(EntityType<?> type) {
    return BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
  }

  private static String biome(ServerLevel level, BlockPos p) {
    return level.getBiome(p).unwrapKey().orElseThrow().location().toString();
  }

  private static List<SpawnerData> pool(ServerLevel level, BlockPos p, MobCategory cat) {
    var list = level.getBiome(p).value().getMobSettings().getMobs(cat);
    return EventHooks.getPotentialSpawns(level, cat, p, list).unwrap();
  }

  private static List<SpawnerData> find(ServerLevel level, BlockPos p, String key) {
    var type = BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(key)).orElseThrow();
    return pool(level, p, type.getCategory()).stream().filter(d -> d.type == type).toList();
  }

  private static void checkEntry(ServerLevel level, BlockPos p, String key) {
    var a = find(level, p, key);
    var b = find(level, p, key);
    require(
        a.size() == 1 && b.size() == 1 && a.getFirst() == b.getFirst(),
        "missing, unstable or duplicated " + key + " at " + p);
    System.out.println("PROBE spawn entry " + biome(level, p) + " " + a);
  }

  static void check(ServerLevel level) {
    boolean ender = BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse(CRIMSON));
    boolean fish =
        BuiltInRegistries.ENTITY_TYPE.containsKey(
            ResourceLocation.parse("netherdepthsupgrade:bonefish"));
    var spots = new HashMap<String, BlockPos>();
    for (int cx = -1; cx <= 1; cx++)
      for (int cz = -1; cz <= 1; cz++)
        for (int y = -1024; y >= -1920; y -= 4) {
          var p = new BlockPos(cx * 16 + 8, y, cz * 16 + 8);
          var b = biome(level, p);
          if (!spots.containsKey(b)
              && b.equals(biome(level, p.offset(-5, 0, -5)))
              && b.equals(biome(level, p.offset(5, 0, 5)))) spots.put(b, p);
        }
    var rift = spots.get("descent:crimson_rift");
    var soul = spots.get("descent:soul_catacombs");
    var sea = spots.get("descent:cinder_sea");
    require(rift != null && soul != null && sea != null, "missing test biome " + spots);
    for (int y : List.of(-999, -800, -120, 70)) {
      var p = new BlockPos(8, y, 8);
      var original =
          level.getBiome(p).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap();
      require(pool(level, p, MobCategory.MONSTER).equals(original), "changed upper biome");
    }
    var structure = WeightedRandomList.create(new SpawnerData(EntityType.BLAZE, 10, 1, 2));
    require(
        EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, rift, structure)
            .unwrap()
            .equals(structure.unwrap()),
        "changed structure spawn list");
    if (Boolean.getBoolean("descentprobe.mobs")) {
      for (var p : List.of(rift, soul, sea)) {
        checkEntry(level, p, "descentprobe:cavern_zombie");
        require(find(level, p, "minecraft:hoglin").isEmpty(), "exclusion ignored");
        require(
            find(level, p, "minecraft:wither").isEmpty()
                && find(level, p, "minecraft:vex").isEmpty(),
            "invalid spawn rule");
      }
      var added = find(level, soul, "minecraft:husk");
      require(
          added.size() == 1
              && added.getFirst().getWeight().asInt() == 37
              && added.getFirst().minCount == 2
              && added.getFirst().maxCount == 3,
          "manual spawn override");
      require(
          find(level, rift, "minecraft:husk").isEmpty()
              && find(level, sea, "minecraft:husk").isEmpty(),
          "manual biome filter");
      for (int y = -1000; y >= -1999; y--) {
        var p = new BlockPos(8, y, 8);
        boolean wanted =
            y >= -1659 && y <= -1320 && biome(level, p).equals("descent:soul_catacombs");
        require(!find(level, p, "minecraft:husk").isEmpty() == wanted, "manual limits at " + p);
      }
      System.out.println("PROBE manual spawn rules passed");
    }
    if (ender) {
      checkEntry(level, rift, CRIMSON);
      checkEntry(level, rift, "endermanoverhaul:warped_forest_enderman");
      checkEntry(level, soul, "endermanoverhaul:soulsand_valley_enderman");
      checkEntry(level, sea, "endermanoverhaul:nether_wastes_enderman");
      require(find(level, soul, CRIMSON).isEmpty(), "wrong custom biome");
      if (spots.containsKey("minecraft:crimson_forest"))
        checkEntry(level, spots.get("minecraft:crimson_forest"), CRIMSON);
      require(
          pool(level, rift, MobCategory.MONSTER).stream()
              .noneMatch(d -> id(d.type).startsWith("creeperoverhaul:")),
          "surface creeper imported");
      natural(level, rift);
    }
    if (fish) {
      for (var p : List.of(rift, soul, sea)) {
        checkEntry(level, p, "netherdepthsupgrade:bonefish");
        checkEntry(level, p, "netherdepthsupgrade:fortressgrouper");
      }
    }
  }

  // Exercise the real natural spawn path in a controlled, dark room in the custom biome.
  // The predicate only rejects unrelated rolls so they don't fill the room.
  private static void natural(ServerLevel level, BlockPos center) {
    var player = new Probe.TestPlayer(level, new GameProfile(UUID.randomUUID(), "Observer"));
    player.setPos(center.getX() + 40, center.getY(), center.getZ());
    level.getServer().setDifficulty(Difficulty.NORMAL, true);
    for (int dx = -7; dx <= 7; dx++)
      for (int dz = -7; dz <= 7; dz++)
        for (int dy = -1; dy <= 4; dy++) {
          boolean edge = Math.max(Math.abs(dx), Math.abs(dz)) == 7 || dy == -1 || dy == 4;
          level.setBlock(
              center.offset(dx, dy, dz),
              (edge ? Blocks.NETHERRACK : Blocks.AIR).defaultBlockState(),
              18);
        }
    var spawned = new ArrayList<Mob>();
    var chunk = level.getChunkAt(center);
    level.players().add(player);
    try {
      level.random.setSeed(8123);
      for (int i = 0; i < 800 && spawned.isEmpty(); i++)
        NaturalSpawner.spawnCategoryForPosition(
            MobCategory.MONSTER,
            level,
            chunk,
            center,
            (type, p, c) ->
                id(type).equals(CRIMSON) && biome(level, p).equals("descent:crimson_rift"),
            (mob, c) -> spawned.add(mob));
      require(
          !spawned.isEmpty(),
          "no natural mob at " + center + " light " + level.getMaxLocalRawBrightness(center));
      for (var mob : spawned) {
        require(mob.getY() <= -1000 && id(mob.getType()).equals(CRIMSON), "wrong natural mob");
        System.out.println(
            "PROBE natural "
                + id(mob.getType())
                + " "
                + mob.blockPosition()
                + " hp "
                + mob.getMaxHealth());
        mob.discard();
      }
    } finally {
      level.players().remove(player);
    }
  }
}
