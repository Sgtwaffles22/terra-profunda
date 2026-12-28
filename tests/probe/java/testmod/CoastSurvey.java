package testmod;

import static testmod.Probe.require;

import descent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;

final class CoastSurvey {
  static StructureStart start(
      ServerLevel level, int x, int z, net.minecraft.resources.ResourceKey<Structure> key) {
    var cp = new ChunkPos(x, z);
    var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(key);
    var start = level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(type);
    require(start != null && start.isValid(), "missing " + key + " at " + cp);
    var ctx = StructurePieceSerializationContext.fromLevel(level);
    var reload = StructureStart.loadStaticStart(ctx, start.createTag(ctx, cp), level.getSeed());
    require(
        reload != null && reload.getBoundingBox().equals(start.getBoundingBox()),
        "saved height " + key);
    if (key == BuiltinStructures.OCEAN_MONUMENT)
      require(
          ((HadalStructures.Monument) reload.getPieces().getFirst()).descent$placed(),
          "lost terrace");
    System.out.println("PROBE " + key.location() + " " + cp + " " + start.getBoundingBox());
    return start;
  }

  static void monument(ServerLevel level, int x, int z) {
    var start = start(level, x, z, BuiltinStructures.OCEAN_MONUMENT);
    var box = start.getPieces().getFirst().getBoundingBox();
    int base = box.minY(), gold = 0, checks = 0;
    require(base < -500 && box.getYSpan() == 23, "monument too high");
    var p = new BlockPos.MutableBlockPos();
    for (int u = box.minX(); u <= box.maxX(); u++)
      for (int v = box.minZ(); v <= box.maxZ(); v++) {
        var chunk = level.getChunk(u >> 4, v >> 4);
        for (int y = base - 1; y >= base - 4; y--) {
          if (!chunk.getBlockState(p.set(u, y, v)).isSolid())
            throw new AssertionError("unsupported " + p);
        }
        if (!chunk.getFluidState(p.set(u, box.maxY() + 2, v)).is(FluidTags.WATER))
          throw new AssertionError("blocked roof " + p);
        for (int y = base; y <= box.maxY(); y++)
          if (chunk.getBlockState(p.set(u, y, v)).is(Blocks.GOLD_BLOCK)) gold++;
        checks++;
      }
    require(gold == 8, "treasure room gold " + gold);
    System.out.println(
        "PROBE "
            + checks
            + " monument columns on rock with submerged roof and "
            + gold
            + " gold blocks");
  }

  static void trial(ServerLevel level, int x, int z) {
    var start = start(level, x, z, BuiltinStructures.TRIAL_CHAMBERS);
    var box = start.getBoundingBox();
    require(box.maxY() < -500 && box.minY() > Depth.HADAL_TOP, "trial outside lower rock");
    int checks = 0, spawners = 0;
    var p = new BlockPos.MutableBlockPos();
    for (int u = box.minX(); u <= box.maxX(); u++)
      for (int v = box.minZ(); v <= box.maxZ(); v++) {
        int top = Integer.MIN_VALUE;
        for (var piece : start.getPieces()) {
          var b = piece.getBoundingBox();
          if (b.minX() <= u && u <= b.maxX() && b.minZ() <= v && v <= b.maxZ())
            top = Math.max(top, b.maxY());
        }
        if (top == Integer.MIN_VALUE) continue;
        var chunk = level.getChunk(u >> 4, v >> 4);
        for (int y = top + 1; y <= top + 4; y++)
          if (!chunk.getBlockState(p.set(u, y, v)).isSolid())
            throw new AssertionError("uncovered " + p);
        for (int y = box.minY(); y <= top; y++)
          if (chunk.getBlockState(p.set(u, y, v)).is(Blocks.TRIAL_SPAWNER)) spawners++;
        checks++;
      }
    require(spawners > 0, "no trial spawners");
    System.out.println("PROBE " + checks + " buried trial columns, " + spawners + " spawners");
  }

  static void scan(ServerLevel level, Climate.Sampler climate) {
    for (int[] point :
        new int[][] {
          {6212, 40, 64}, {6596, 0, 40}, {6692, -2, 24}, {6788, -550, -200}, {6884, -1400, -700}
        }) {
      int z = point[0];
      int bed =
          level.getChunk(-3072 >> 4, z >> 4).getHeight(Heightmap.Types.OCEAN_FLOOR, 0, z & 15);
      System.out.println(
          "PROBE shelf Z "
              + z
              + " offshore "
              + (int) HadalOcean.offshore(climate, -3072, z)
              + " measured bed "
              + bed);
      require(bed >= point[1] && bed <= point[2], "unexpected depth at " + z);
    }
    monument(level, -1050, 499);
    trial(level, 955, -292);
  }
}
