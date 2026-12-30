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

  static BlockPos large(ServerLevel l, Climate.Sampler climate, Strata source, boolean focused) {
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
    if (source.flatOceans) iceFloor(l, climate, source);
    if (!focused) largeStructures(l, source.flatOceans);
    return deepWater(l, climate, source);
  }

  private static void largeStructures(ServerLevel l, boolean flat) {
    WreckSurvey.check(l, -1128, -1085, BuiltinStructures.SHIPWRECK);
    if (flat) {
      WreckSurvey.check(l, -229, 182, BuiltinStructures.OCEAN_RUIN_COLD);
      monument(l, -367, 85);
    }
    trial(l, -398, 40);
    // This trench site is level in both profiles. Verify all six layers of
    // support across the ruin rather than relying on the roof heightmap.
    WreckSurvey.check(l, -932, -395, BuiltinStructures.OCEAN_RUIN_COLD);
  }

  private static boolean plateau(Climate.Sampler climate, Strata source, int x, int z, int y) {
    // Check the complete interpolation footprint, including the next chunk's edge.
    for (int dx = 0; dx <= 16; dx += 4)
      for (int dz = 0; dz <= 16; dz += 4)
        if (HadalOcean.seabed(climate, x + dx, z + dz, source) != y) return false;
    return true;
  }

  private static void iceFloor(ServerLevel level, Climate.Sampler climate, Strata source) {
    // Sample ice during carving so the check is independent of later snow and ice features.
    // The ordinary floor heightmap includes the cap. Inspect the wet column underneath it.
    var p = new BlockPos.MutableBlockPos();
    int visited = 0;
    for (int i = 0; i < 2048 && visited < 24; i++) {
      int x0 = -6656 + (i % 64) * 32, z0 = (i / 64) * 48;
      var biome = source.getNoiseBiome(x0 >> 2, 15, z0 >> 2, climate);
      if (!biome.is(net.minecraft.world.level.biome.Biomes.DEEP_FROZEN_OCEAN)
          && !biome.is(net.minecraft.world.level.biome.Biomes.FROZEN_OCEAN)) continue;
      if (HadalOcean.seabed(climate, x0, z0, source) > -100) continue;
      var c = level.getChunk(x0 >> 4, z0 >> 4, ChunkStatus.CARVERS, true);
      visited++;
      int checked = 0;
      for (int x = x0; x < x0 + 16; x++)
        for (int z = z0; z < z0 + 16; z++) {
          if (!c.getBlockState(p.set(x, 62, z)).is(Blocks.PACKED_ICE)) continue;
          int bed = HadalOcean.seabed(climate, x, z, source);
          if (bed > -100) continue;
          int y = 61;
          while (y >= 0 && c.getBlockState(p.set(x, y, z)).is(Blocks.PACKED_ICE)) y--;
          if (!c.getFluidState(p.set(x, y, z)).is(FluidTags.WATER)) continue;
          for (; y > bed; y--) {
            var state = c.getBlockState(p.set(x, y, z));
            if (state.getFluidState().is(FluidTags.WATER) || state.is(Blocks.PACKED_ICE)) continue;
            var column = new StringBuilder();
            for (int h = 65; h >= Math.max(0, y - 2); h--) {
              var b = c.getBlockState(new BlockPos(x, h, z));
              column.append(b.is(Blocks.PACKED_ICE) ? 'I' : b.is(Blocks.WATER) ? '~' : b.isAir() ? '.' : '#');
            }
            throw new AssertionError("pillar under floating iceberg " + p + " " + state
                + " designed floor " + bed + " from Y65 " + column);
          }
          require(c.getBlockState(p.set(x, bed, z)).isSolid(), "missing bed under ice " + p);
          checked++;
        }
      if (checked > 0) {
        System.out.println("PROBE underwater floor below " + checked + " ice caps at " + c.getPos());
        return;
      }
    }
    throw new AssertionError("no submerged ice cap in " + visited + " frozen ocean chunks");
  }

  static boolean checkSand(net.minecraft.world.level.chunk.ChunkAccess chunk,
      BlockPos.MutableBlockPos p, int x, int bed, int z) {
    if (chunk.getBlockState(p.set(x, bed, z)).is(Blocks.MAGMA_BLOCK)) return false;
    for (int d = 0; d < 3; d++)
      require(chunk.getBlockState(p.set(x, bed - d, z)).is(Blocks.SAND),
          "missing sand layer " + d + " at " + p);
    var base = chunk.getBlockState(p.set(x, bed - 3, z));
    require(base.isSolid() && !base.is(Blocks.SAND), "missing rock below sand " + p);
    return true;
  }

  private static BlockPos deepWater(ServerLevel l, Climate.Sampler climate, Strata source) {
    BlockPos pit = null, plain = null;
    int basin = HadalOcean.basinFloor(source);
    if (source.flatOceans)
      require(basin == -1028 && basin > source.seaFloor(), "basin and trench levels");
    for (int u = -4096; u < 4096 && (pit == null || plain == null); u += 64)
      for (int v = -4096; v < 4096 && (pit == null || plain == null); v += 64) {
        if (HadalOcean.offshore(climate, u, v) < 528) continue;
        var biome = source.getNoiseBiome(u >> 2, 15, v >> 2, climate);
        if (!biome.is(net.minecraft.tags.BiomeTags.IS_OCEAN)
            || biome.is(net.minecraft.world.level.biome.Biomes.FROZEN_OCEAN)
            || biome.is(net.minecraft.world.level.biome.Biomes.DEEP_FROZEN_OCEAN)) continue;
        int y = HadalOcean.seabed(climate, u, v, source);
        if (plain == null && !source.flatOceans && y > -400 && y < 0) plain = new BlockPos(u, y, v);
        boolean trench = pit == null && y == source.seaFloor();
        if (trench || (source.flatOceans && plain == null && y == basin)) {
          if (source.flatOceans && !plateau(climate, source, u, v, y)) continue;
          var cp = new ChunkPos(u >> 4, v >> 4);
          l.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_REFERENCES, true);
          if (l.structureManager().startsForStructure(cp, structure -> true).stream()
              .anyMatch(start -> start.getBoundingBox().minY() < 63
                  && start.getBoundingBox().maxY() >= y - 8)) continue;
          if (trench) pit = new BlockPos(u, y, v);
          else plain = new BlockPos(u, y, v);
        }
      }
    require(pit != null && plain != null, "missing distinct open ocean and trench sites");
    var chunk = l.getChunkAt(plain);
    int sandy = 0;
    if (source.flatOceans) {
      var p = new BlockPos.MutableBlockPos();
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) {
          int wx = plain.getX() + x, wz = plain.getZ() + z;
          require(chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) == basin,
              "unexpected raised seabed at " + wx + "," + wz);
          require(chunk.getBlockState(p.set(wx, basin, wz)).isSolid(), "open basin floor " + p);
          if (checkSand(chunk, p, wx, basin, wz)) sandy++;
          for (int y = basin + 1; y <= 62; y++)
            if (!chunk.getFluidState(p.set(wx, y, wz)).is(FluidTags.WATER))
              throw new AssertionError("gap or raised block " + p);
        }
      require(sandy > 240, "too few sandy basin columns");
      System.out.println("PROBE sandy basin columns with three layers on rock=" + sandy);
      System.out.println("PROBE 256 level basin columns " + plain + ", distinct trench " + pit);
    } else {
      int bed = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, 0, 0);
      require(bed < 0 && bed >= plain.getY(), "legacy submerged peak missing");
      System.out.println("PROBE legacy offshore mountain " + plain + " bed " + bed);
    }
    return pit;
  }

  static void scan(ServerLevel level, Climate.Sampler climate, Strata source, boolean focused) {
    int tintSite = 6368;
    if (source.flatOceans) {
      tintSite = -1;
      // Follow the seed-zero shelf through the entire drop, including chunk boundaries.
      int previous = 63, ramp = 0;
      for (int z = 6212; z <= 6528; z++) {
        int h = HadalOcean.seabed(climate, -3072, z, source);
        require(Math.abs(previous - h) < 64, "cliff at shelf transition Z " + z);
        if (h < -60 && h > HadalOcean.basinFloor(source) + 60) ramp++;
        // The new shelf is wider near small islands. Sample within the fade band.
        if (tintSite == -1 && h <= 0 && h >= -23) tintSite = z;
        previous = h;
      }
      require(tintSite >= 0, "shelf skipped fade band");
      require(ramp >= 30, "shelf lost its descending slope");
      System.out.println("PROBE smooth shelf transition over " + ramp + " intermediate depths");
    }
    for (int[] point :
        new int[][] {
          {6212, 40, 64}, {6304, 15, 40}, {tintSite, source.flatOceans ? -23 : -2, source.flatOceans ? 0 : 24}, {6432, -550, -200}, {6528, -1400, -700}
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
      if (z == tintSite) require(faces[0] > 0 && faces[0] < OceanMask.LAYERS, "missing shelf tint");
      if (z == 6432 || z == 6528) require(faces[0] == OceanMask.LAYERS, "missing deep backing");
      if (source.flatOceans && (z == 6432 || z == 6528))
        require(bed == HadalOcean.seabed(climate, -3072, z, source) && bed < OceanMask.BOTTOM && (z < 6528 || bed < -700),
            "unexpected open shelf depth at " + z);
      else require(bed >= point[1] && bed <= point[2], "unexpected depth at " + z);
    }
    if (focused) return;
    if (source.flatOceans) monument(level, -1524, -50);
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
