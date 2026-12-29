package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.*;
import descent.gear.Equipment;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class CacheProbe {
  static BlockPos scan(ChunkAccess c, Caches.Band b) {
    var target = Equipment.cache(b.relic);
    BlockPos cache = null;
    var pos = c.getPos();
    for (int sy = c.getSectionIndex(b.low); sy <= c.getSectionIndex(b.high); sy++) {
      var sec = c.getSection(sy);
      if (!sec.maybeHas(s -> s.is(target))) continue;
      for (int y = 0; y < 16; y++)
        for (int z = 0; z < 16; z++)
          for (int x = 0; x < 16; x++) {
            if (!sec.getBlockState(x, y, z).is(target)) continue;
            require(cache == null, "duplicate " + b);
            int h = c.getMinBuildHeight() + sy * 16 + y;
            require(h >= b.low && h <= b.high, "wrong range " + b + " " + h);
            cache = new BlockPos(pos.getMinBlockX() + x, h, pos.getMinBlockZ() + z);
          }
    }
    return cache;
  }

  static void check(ServerLevel l, ChunkAccess c, BlockPos pos, Caches.Band b) {
    require(b.candidate(l.getSeed(), c.getPos()), "owner mismatch " + c.getPos());
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        for (int y = -2; y < 2; y++) {
          if (x == 0 && z == 0 && y == 0) continue;
          var at = pos.offset(x, y, z);
          var state = c.getBlockState(at);
          require(
              state.getFluidState().isEmpty()
                  && (y < 0 ? state.isCollisionShapeFullBlock(c, at) : state.isAir()),
              "bad floor/air " + b + " " + at + " " + state);
        }
      }
    if (c.hasAnyStructureReferences())
      for (var start : l.structureManager().startsForStructure(c.getPos(), s -> true))
        for (var piece : start.getPieces())
          require(
              !piece
                  .getBoundingBox()
                  .intersects(BoundingBox.fromCorners(pos.offset(-4, -4, -4), pos.offset(4, 4, 4))),
              "structure intersection");
  }

  static void safety(ServerLevel l) {
    ChunkAccess c = l.getChunk(0, 0);
    BlockPos p = new BlockPos(8, 200, 8);
    for (int dx = -3; dx <= 3; dx++)
      for (int dz = -3; dz <= 3; dz++)
        for (int y = -2; y <= 2; y++)
          c.setBlockState(p.offset(dx, y, dz), (y < 0 ? STONE : AIR).defaultBlockState(), false);
    require(Caches.safe(c, p, List.of()), "level dry floor rejected");
    require(!Caches.safe(c, p.offset(-7, 0, 0), List.of()), "chunk edge");
    require(
        !Caches.safe(c, p, List.of(BoundingBox.fromCorners(p.east(4), p.east(9)))),
        "near structure");
    for (var t : List.of(AIR, WATER, LAVA, CHEST, GRAVEL, MAGMA_BLOCK)) {
      var at = p.offset(-1, -2, 1);
      c.setBlockState(at, t.defaultBlockState(), false);
      require(!Caches.safe(c, p, List.of()), "placed on " + t);
      c.setBlockState(at, STONE.defaultBlockState(), false);
    }
    c.setBlockState(p.above(), DEEPSLATE.defaultBlockState(), false);
    require(!Caches.safe(c, p, List.of()), "no headroom");
    c.setBlockState(p.above(), AIR.defaultBlockState(), false);
    c.setBlockState(p.south(2), LAVA.defaultBlockState(), false);
    require(!Caches.safe(c, p, List.of()), "wet site");
    for (var d : Direction.Plane.HORIZONTAL)
      c.setBlockState(p.relative(d, 2), STONE.defaultBlockState(), false);
    require(!Caches.safe(c, p, List.of()), "trapped");
    for (var b : Caches.Band.values())
      for (int a = -4; a < 4; a++)
        for (int z = -4; z < 4; z++) {
          int matches = 0;
          for (int i = 0; i < 144; i++) {
            var cp = new ChunkPos(12 * a + i % 12, 12 * z + i / 12);
            if (b.candidate(l.getSeed(), cp)) matches++;
          }
          require(matches == 1, "candidate count " + b + " " + matches);
        }
    System.out.println("PROBE owner uniqueness 256 regions, cache safety and rejected sites");
  }

  static void run(ServerLevel l) {
    boolean off = Boolean.getBoolean("descentprobe.gearoff");
    boolean longRun = Boolean.getBoolean("descentprobe.longsites");
    int count = longRun ? Integer.getInteger("descentprobe.sites", 100) : off ? 4 : 5;
    require(l.structureManager().shouldGenerateStructures() != off, "structures mode");
    int[] passes = new int[4];
    boolean saved = false;
    for (int i = 0; i < count; i++) {
      int region = i + Integer.getInteger("descentprobe.offset", 0);
      int rx = region % 10 - 5, rz = region / 10 - 5;
      for (var band : Caches.Band.values()) {
        var pos = band.owner(l.getSeed(), rx, rz);
        var c = l.getChunk(pos.x, pos.z, ChunkStatus.FEATURES, true);
        var found = scan(c, band);
        if (found != null) {
          require(!off, "structures disabled");
          check(l, c, found, band);
          if (passes[band.ordinal()]++ == 0)
            System.out.println("PROBE cache " + band + " " + found);
          if (!saved) {
            var full = l.getChunk(pos.x, pos.z);
            require(found.equals(scan(full, band)), "feature to full");
            StorageProbe.check(l, full);
            saved = true;
          }
        }
      }
      if (longRun) {
        for (int j = 0; j < 4; j++) l.getChunkSource().tick(() -> true, false);
        if (i % 5 == 4)
          System.out.println(
              "PROBE cache regions "
                  + (i + 1)
                  + " successes "
                  + Arrays.toString(passes)
                  + " loaded "
                  + l.getChunkSource().getLoadedChunksCount());
      }
    }
    System.out.println(
        "PROBE cache candidates per band "
            + count
            + " placed "
            + Arrays.toString(passes)
            + " structures "
            + !off);
    if (!off && longRun && count >= 25) for (var n : passes) require(n > 0, "no successes");
    if (!off && !longRun) require(saved, "no caches placed");
  }
}
