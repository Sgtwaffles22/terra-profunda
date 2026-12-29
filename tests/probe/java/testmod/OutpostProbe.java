package testmod;

import static testmod.Probe.require;

import java.nio.file.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

final class OutpostProbe {
  // Vanilla can grow sprouts and roots after building placement. Check the
  // player's clearance after decoration, including hazards with no collision.
  static boolean walkable(LevelChunk c, BlockPos pos) {
    var state = c.getBlockState(pos);
    return state.getFluidState().isEmpty()
        && !state.is(net.minecraft.tags.BlockTags.FIRE)
        && state.getCollisionShape(c, pos).isEmpty();
  }

  static boolean landing(LevelChunk c, int x, int y, int z) {
    for (int h = 1; h >= -1; h--) {
      var step = new BlockPos(x, y + h, z);
      var b = c.getBlockState(step);
      if (!walkable(c, step))
        return b.isSolid() && walkable(c, step.above()) && walkable(c, step.above(2));
    }
    return false;
  }

  static void check(ServerLevel level) throws Exception {
    int found = 0, checked = 0;
    for (var line : Files.readAllLines(Path.of("sites.txt"))) {
      var parts = line.split(" ");
      int x = Integer.parseInt(parts[0]), z = Integer.parseInt(parts[1]);
      var pos = new BlockPos.MutableBlockPos();
      var chunk =
          level.getChunk(
              x >> 4, z >> 4, checked < 4 ? ChunkStatus.FULL : ChunkStatus.SURFACE, true);
      checked++;
      if (checked <= 4)
        System.out.println(
            "PROBE former floor " + x + " " + z + " " + chunk.getBlockState(pos.set(x, -1812, z)));
      for (int y = -1948; y <= -1789; y++) {
        if (!chunk.getBlockState(pos.set(x, y + 1, z)).is(Blocks.SPAWNER)) continue;
        if (!chunk.getBlockState(pos.set(x - 4, y, z)).is(Blocks.SOUL_SAND)) continue;
        System.out.println("PROBE keep " + x + " " + y + " " + z);
        var built = level.getChunk(x >> 4, z >> 4);
        for (int dx = -7; dx <= 6; dx++)
          for (int dz = -7; dz <= 6; dz++) {
            var floor = built.getBlockState(pos.set(x + dx, y, z + dz));
            require(
                floor.is(Blocks.NETHER_BRICKS) || floor.is(Blocks.SOUL_SAND),
                "broken floor " + pos);
            int depth = 1;
            while (depth <= 3
                && built.getBlockState(pos.set(x + dx, y - depth, z + dz)).is(Blocks.NETHER_BRICKS))
              depth++;
            for (int h = depth; h < depth + 3; h++) {
              var state = built.getBlockState(pos.set(x + dx, y - h, z + dz));
              require(
                  state.isSolid()
                      && state.getFluidState().isEmpty()
                      && !state.is(Blocks.NETHER_BRICKS)
                      && !(state.getBlock()
                          instanceof net.minecraft.world.level.block.FallingBlock),
                  "unsupported keep " + pos);
            }
            require(
                built.getBlockState(pos.set(x + dx, y + 7, z + dz)).is(Blocks.NETHER_BRICKS),
                "broken roof " + pos);
          }
        require(
            built.getBlockEntity(pos.set(x, y + 1, z))
                instanceof net.minecraft.world.level.block.entity.SpawnerBlockEntity,
            "spawner");
        var spawner = built.getBlockEntityNbtForSaving(pos, level.registryAccess());
        require(
            spawner
                .getCompound("SpawnData")
                .getCompound("entity")
                .getString("id")
                .equals("minecraft:blaze"),
            "wrong spawner");
        boolean door = false;
        for (int edge : new int[] {-8, 7}) {
          door |= landing(built, x - 1, y, z + edge) && landing(built, x, y, z + edge);
          door |= landing(built, x + edge, y, z - 1) && landing(built, x + edge, y, z);
        }
        require(door, "blocked doorway");
        found++;
      }
    }
    System.out.println("PROBE checked " + checked + " candidates, " + found + " supported");
    require(found > 0, "no surviving outposts");
  }
}
