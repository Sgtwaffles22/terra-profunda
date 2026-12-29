package testmod;

import static testmod.Probe.require;

import descent.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;

final class WreckSurvey {
  static void scan(ServerLevel l) {
    var oldPeak = new BlockPos(-2776, 78, 7353);
    require(l.getBlockState(oldPeak).isAir(), "raised island above the sea");
    require(l.getFluidState(oldPeak.atY(62)).is(net.minecraft.tags.FluidTags.WATER),
        "former island is not open water");
    System.out.println("PROBE former volcanic island is submerged");
    check(l, -210, 444, BuiltinStructures.SHIPWRECK);
    check(l, -194, 445, BuiltinStructures.OCEAN_RUIN_WARM);
    check(l, 188, -491, BuiltinStructures.OCEAN_RUIN_COLD);
    var beach = CoastSurvey.start(l, -919, -376, BuiltinStructures.SHIPWRECK_BEACHED);
    require(
        !((HadalStructures.SeabedPiece) beach.getPieces().getFirst()).descent$anchored(),
        "beached wreck moved");
  }

  static void check(ServerLevel l, int x, int z, ResourceKey<Structure> key) {
    var start = CoastSurvey.start(l, x, z, key);
    var ctx = StructurePieceSerializationContext.fromLevel(l);
    var saved =
        StructureStart.loadStaticStart(ctx, start.createTag(ctx, new ChunkPos(x, z)), l.getSeed());
    int n = 0, chests = 0, touch = 0, suspicious = 0;
    var p = new BlockPos.MutableBlockPos();
    var seen = new java.util.HashSet<BoundingBox>();
    for (var piece : saved.getPieces()) {
      require(
          piece instanceof HadalStructures.SeabedPiece sea && sea.descent$anchored(),
          "missing anchor");
      var box = piece.getBoundingBox();
      if (!seen.add(box)) continue;
      require(box.minY() < 0 && box.minY() > Depth.HADAL_TOP, "not on deep bed " + box);
      for (int u = box.minX(); u <= box.maxX(); u++)
        for (int v = box.minZ(); v <= box.maxZ(); v++) {
          var chunk = l.getChunk(u >> 4, v >> 4);
          for (int h = 1; h <= 3; h++)
            if (!chunk.getBlockState(p.set(u, box.minY() - h, v)).isSolid())
              throw new AssertionError("missing floor " + p);
          n++;
          for (int y = box.minY(); y <= box.maxY(); y++) {
            var b = chunk.getBlockState(p.set(u, y, v));
            if (y == box.minY() && b.isSolid()) touch++;
            if (b.is(Blocks.CHEST)) chests++;
            if (b.is(Blocks.SUSPICIOUS_SAND) || b.is(Blocks.SUSPICIOUS_GRAVEL)) suspicious++;
          }
        }
    }
    System.out.println(
        "PROBE seabed "
            + key.location()
            + " pieces="
            + saved.getPieces().size()
            + " columns="
            + n
            + " touching="
            + touch
            + " chests="
            + chests
            + " suspicious="
            + suspicious);
    if (key != BuiltinStructures.SHIPWRECK) require(suspicious > 0, "missing archaeology " + key);
    require(touch > 0 && chests > 0, "missing structure " + key);
  }
}
