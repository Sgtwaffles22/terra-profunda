package testmod;

import static testmod.Probe.require;

import descent.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;

final class WreckSurvey {
  private static void rejected(ServerLevel level, int x, int z, ResourceKey<Structure> key) {
    var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(key);
    var start = level.getChunk(x, z, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(type);
    require(
        start == null || !start.isValid(), key.location() + " over a steep drop " + x + ", " + z);
  }

  static void footprints(ServerLevel l, boolean large, boolean flat) {
    if (!large) {
      // These shallow sites straddle original Minecraft terrain and the carved shelf.
      rejected(l, -1142, -1005, BuiltinStructures.SHIPWRECK);
      rejected(l, -949, -110, BuiltinStructures.OCEAN_RUIN_WARM);
      rejected(l, -1526, -1173, BuiltinStructures.OCEAN_MONUMENT);
      CoastSurvey.start(l, -1141, -274, BuiltinStructures.SHIPWRECK);
      CoastSurvey.start(l, -960, -257, BuiltinStructures.OCEAN_RUIN_COLD);
      CoastSurvey.start(l, -959, -177, BuiltinStructures.OCEAN_RUIN_WARM);
      System.out.println("PROBE protected uneven shelf, preserved shallow wreck and ruins");
    }
    if (!flat) {
      // These deep sites are level only with the newer ocean profile.
      if (large) {
        rejected(l, -229, 182, BuiltinStructures.OCEAN_RUIN_COLD);
        rejected(l, -367, 85, BuiltinStructures.OCEAN_MONUMENT);
        CoastSurvey.start(l, -1128, -1085, BuiltinStructures.SHIPWRECK);
      } else {
        rejected(l, -210, 444, BuiltinStructures.SHIPWRECK);
        rejected(l, -1524, -50, BuiltinStructures.OCEAN_MONUMENT);
      }
      System.out.println("PROBE checked legacy ocean slopes");
      return;
    }
    // Seed-zero controls. Each of these rejected sites previously had a registered start.
    if (large) {
      rejected(l, -670, -479, BuiltinStructures.OCEAN_RUIN_WARM);
      rejected(l, -774, -412, BuiltinStructures.OCEAN_RUIN_COLD);
      rejected(l, -281, -24, BuiltinStructures.SHIPWRECK);
      rejected(l, -1522, -1239, BuiltinStructures.OCEAN_MONUMENT);
      rejected(l, -465, -26, BuiltinStructures.RUINED_PORTAL_OCEAN);
      CoastSurvey.start(l, -674, -457, BuiltinStructures.OCEAN_RUIN_WARM);
      CoastSurvey.start(l, -229, 182, BuiltinStructures.OCEAN_RUIN_COLD);
      CoastSurvey.start(l, -1128, -1085, BuiltinStructures.SHIPWRECK);
      CoastSurvey.start(l, -367, 85, BuiltinStructures.OCEAN_MONUMENT);
    } else {
      rejected(l, -791, -193, BuiltinStructures.OCEAN_RUIN_COLD);
      rejected(l, -1143, -133, BuiltinStructures.SHIPWRECK);
      rejected(l, -1050, 499, BuiltinStructures.OCEAN_MONUMENT);
      rejected(l, -432, 182, BuiltinStructures.RUINED_PORTAL_OCEAN);
      CoastSurvey.start(l, -194, 445, BuiltinStructures.OCEAN_RUIN_WARM);
      CoastSurvey.start(l, 188, -491, BuiltinStructures.OCEAN_RUIN_COLD);
      CoastSurvey.start(l, -210, 444, BuiltinStructures.SHIPWRECK);
      CoastSurvey.start(l, -1524, -50, BuiltinStructures.OCEAN_MONUMENT);
    }
    // Vanilla placed these templates at Y 47 and Y 37 before the deep ocean was carved.
    var portal =
        CoastSurvey.start(
            l, large ? -457 : -461, large ? -759 : -859, BuiltinStructures.RUINED_PORTAL_OCEAN);
    var piece = portal.getPieces().getFirst();
    var box = piece.getBoundingBox();
    var source = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    require(
        piece instanceof HadalStructures.SeabedPiece sea
            && sea.descent$anchored()
            && box.minY() == HadalOcean.basinFloor(source) + 1,
        "portal above basin");
    int frame = 0, chests = 0;
    var pos = new BlockPos.MutableBlockPos();
    for (int x = box.minX(); x <= box.maxX(); x++)
      for (int z = box.minZ(); z <= box.maxZ(); z++) {
        var chunk = l.getChunk(x >> 4, z >> 4);
        require(
            chunk.getBlockState(pos.set(x, box.minY() - 1, z)).isSolid(),
            "unsupported ocean portal " + pos);
        for (int y = box.minY(); y <= box.maxY(); y++) {
          var state = chunk.getBlockState(pos.set(x, y, z));
          if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) frame++;
          if (state.is(Blocks.CHEST)) chests++;
        }
      }
    require(frame > 0 && chests == 1, "missing portal frame or chest");
    System.out.println("PROBE steep sites skipped, supported ocean portal with frame and chest");
  }

  // Optional same-seed fixtures supplied by the test runner. The old brick,
  // cracked and mossy templates shared a raised terrace at both sites.
  static void steep(ServerLevel l) {
    rejected(l, 3, 48, BuiltinStructures.OCEAN_RUIN_COLD);
    ledge(l, 48, 767, 53, 774, new BlockPos(52, 0, 768), Direction.NORTH, 55);
    rejected(l, -12, 20, BuiltinStructures.OCEAN_RUIN_COLD);
    ledge(l, -193, 319, -186, 327, new BlockPos(-187, 0, 320), Direction.EAST, 50);
  }

  private static void ledge(
      ServerLevel l, int x0, int z0, int x1, int z1, BlockPos lip, Direction out, int oldStep) {
    var source = (Strata) l.getChunkSource().getGenerator().getBiomeSource();
    var climate = l.getChunkSource().randomState().sampler();
    require(source.flatOceans && source.size() == 1, "expected Large Oceans");
    int min = 63, max = -2032;
    for (int x = x0; x <= x1; x++)
      for (int z = z0; z <= z1; z++) {
        int bed = HadalOcean.seabed(climate, x, z, source);
        int actual =
            l.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.OCEAN_FLOOR, x & 15, z & 15);
        require(
            actual == bed, "artificial ledge at " + x + ", " + z + ": " + actual + " vs " + bed);
        min = Math.min(min, bed);
        max = Math.max(max, bed);
      }
    var adjacent = lip.relative(out);
    int edge =
        Math.abs(
            HadalOcean.seabed(climate, lip.getX(), lip.getZ(), source)
                - HadalOcean.seabed(climate, adjacent.getX(), adjacent.getZ(), source));
    require(max - min >= 40 && max < -350 && edge < oldStep, "expected steep fixture");
    int columns = (x1 - x0 + 1) * (z1 - z0 + 1);
    System.out.println(
        "PROBE " + columns + " natural floor columns at rejected cold ruin, border step " + edge);
  }

  static void scan(ServerLevel l, boolean flat) {
    var oldPeak = new BlockPos(-2776, 78, 7353);
    require(l.getBlockState(oldPeak).isAir(), "raised island above the sea");
    require(
        l.getFluidState(oldPeak.atY(62)).is(net.minecraft.tags.FluidTags.WATER),
        "former island is not open water");
    System.out.println("PROBE former volcanic island is submerged");
    if (flat) {
      check(l, -210, 444, BuiltinStructures.SHIPWRECK);
      check(l, -194, 445, BuiltinStructures.OCEAN_RUIN_WARM);
      check(l, 188, -491, BuiltinStructures.OCEAN_RUIN_COLD);
    }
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
          for (int h = 1; h <= 6; h++)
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
