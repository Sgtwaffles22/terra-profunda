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
    var center = box.getCenter();
    require(
        box.minY()
            == HadalOcean.seabed(
                    level.getChunkSource().randomState().sampler(),
                    center.getX(),
                    center.getZ(),
                    (descent.Strata) level.getChunkSource().getGenerator().getBiomeSource())
                + 1,
        "monument off lattice");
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

  static BlockPos large(ServerLevel l, Climate.Sampler climate, descent.Strata source) {
    int x = 3008, z = 2496;
    int land = l.getChunk(x >> 4, z >> 4).getHeight(Heightmap.Types.OCEAN_FLOOR, 0, 0);
    require(land >= 70, "island missing");
    for (int i = 0; i < 16; i++) {
      double a = i * Math.PI / 8;
      require(
          HadalOcean.offshore(climate, x + (int) (288 * Math.cos(a)), z + (int) (288 * Math.sin(a)))
              >= 50,
          "island joined mainland");
    }
    System.out.println("PROBE island " + x + " " + z + " Y " + land);
    // Packed ice and icebergs interrupt the water column. Their pixels
    // must not be covered by the deep water backdrop.
    var ice = l.getChunk(-6656 >> 4, 0);
    require(
        ice.getBlockState(new BlockPos(-6656, 62, 0)).is(Blocks.PACKED_ICE)
            && descent.OceanMask.scan(ice) != descent.OceanMask.FULL,
        "iceberg masked");
    WreckSurvey.check(l, -281, -24, BuiltinStructures.SHIPWRECK);
    WreckSurvey.check(l, -229, 182, BuiltinStructures.OCEAN_RUIN_COLD);
    monument(l, -367, 85);
    trial(l, -398, 40);
    // The heightmap here reports the roof of a water-filled ocean ruin.
    // Check its base separately from bare trench columns.
    var ruins = l.getChunk(-4096 >> 4, 3840 >> 4);
    var roof = new BlockPos(-4092, -1722, 3841);
    require(ruins.getBlockState(roof).is(Blocks.STONE_BRICK_STAIRS), "missing trench ruin");
    for (int i = 0; i < 6; i++)
      require(
          ruins.getBlockState(roof.atY(HadalOcean.FLOOR - i)).isSolid(),
          "leaking trench foundation");
    BlockPos pit = null, peak = null;
    for (int u = -4096; u < 4096 && (pit == null || peak == null); u += 64)
      for (int v = -4096; v < 4096 && (pit == null || peak == null); v += 64) {
        if (HadalOcean.offshore(climate, u, v) < 528) continue;
        var biome = source.getNoiseBiome(u >> 2, 15, v >> 2, climate);
        if (!biome.is(net.minecraft.tags.BiomeTags.IS_OCEAN)
            || biome.is(net.minecraft.world.level.biome.Biomes.FROZEN_OCEAN)
            || biome.is(net.minecraft.world.level.biome.Biomes.DEEP_FROZEN_OCEAN)) continue;
        int y = HadalOcean.floor(climate, u, v);
        if (peak == null && y > -400 && y < 0) peak = new BlockPos(u, y, v);
        if (pit == null && y == HadalOcean.FLOOR) {
          var cp = new ChunkPos(u >> 4, v >> 4);
          l.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_REFERENCES, true);
          if (l.structureManager().startsForStructure(cp, structure -> true).stream()
              .noneMatch(start -> start.getBoundingBox().minY() < -1650))
            pit = new BlockPos(u, y, v);
        }
      }
    require(pit != null && peak != null, "open ocean mountains or trenches missing");
    int bed = l.getChunkAt(peak).getHeight(Heightmap.Types.OCEAN_FLOOR, 0, 0);
    System.out.println("PROBE offshore mountain " + peak + " bed " + bed);
    require(bed < 0 && bed >= peak.getY(), "submerged peak missing");
    return pit;
  }

  static void scan(ServerLevel level, Climate.Sampler climate) {
    for (int[] point :
        new int[][] {
          {6212, 40, 64}, {6304, 15, 40}, {6368, -2, 24}, {6432, -550, -200}, {6528, -1400, -700}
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
      var mask = OceanMask.scan(level.getChunk(-3072 >> 4, z >> 4));
      int[] faces = {0};
      for (int layer = 0; layer < OceanMask.LAYERS; layer++)
        mask.emit(
            layer,
            0,
            0,
            (a, b, u, v) -> {
              if (a == 0 && b <= (z & 15) && (z & 15) < v) faces[0]++;
            });
      if (z == 6212 || z == 6304) require(faces[0] == 0, "covered shelf");
      if (z == 6368) require(faces[0] > 0 && faces[0] < OceanMask.LAYERS, "missing shelf tint");
      if (z == 6432 || z == 6528) require(faces[0] == OceanMask.LAYERS, "missing deep backing");
      require(bed >= point[1] && bed <= point[2], "unexpected depth at " + z);
    }
    monument(level, -1050, 499);
    // This former site now lies above a trench. Reject it if the layout
    // and rock cover would extend through the Nether boundary.
    var trial =
        level
            .registryAccess()
            .registryOrThrow(Registries.STRUCTURE)
            .getOrThrow(BuiltinStructures.TRIAL_CHAMBERS);
    var unsafe =
        level.getChunk(955, -292, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(trial);
    require(unsafe == null || !unsafe.isValid(), "chamber crossing trench floor");
    trial(level, -360, -115);
  }
}
