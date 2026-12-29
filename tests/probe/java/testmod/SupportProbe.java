package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;

final class SupportProbe {
  final ProtoChunk c, east;
  final Support s;

  static ProtoChunk blank(ServerLevel level, int x) {
    return new ProtoChunk(
        new ChunkPos(x, 0),
        UpgradeData.EMPTY,
        level,
        level.registryAccess().registryOrThrow(Registries.BIOME),
        null);
  }

  SupportProbe(ServerLevel level) {
    c = blank(level, 0);
    east = blank(level, 1);
    s = Support.begin(c);
  }

  void put(int x, int y, int z, Block b) {
    put(x, y, z, b.defaultBlockState());
  }

  void put(int x, int y, int z, BlockState b) {
    c.getSection(c.getSectionIndex(y)).setBlockState(x, y & 15, z, b, false);
    s.track(x, y, z, b);
  }

  void expect(int x, int y, int z, Block b) {
    var p = new BlockPos(x, y, z);
    require(c.getBlockState(p).is(b), "expected " + b + " at " + p + " saw " + c.getBlockState(p));
  }

  // Ensure breadth-first expansion counts unique inspected cells, with no
  // carry-over from a previous component even in the same vertical page.
  void borderLimit() {
    for (int x = 16; x <= 29; x++)
      for (int z = 1; z <= 14; z++)
        for (int y = -1640; y <= -1570; y++)
          east.setBlockState(new BlockPos(x, y, z), STONE.defaultBlockState(), false);
    put(15, -1600, 8, STONE);
    for (int y : new int[] {-1409, -1402, -1395}) {
      put(15, y, 6, STONE);
      for (int x = 16; x < 24; x++)
        east.setBlockState(new BlockPos(x, y, 6), STONE.defaultBlockState(), false);
    }
    Support.finish((x, z) -> x == 1 && z == 0 ? east : null, c);
    expect(15, -1600, 8, STONE);
    for (int y : new int[] {-1409, -1402, -1395}) expect(15, y, 6, AIR);
    require(east.getBlockState(new BlockPos(21, -1402, 6)).is(STONE), "neighbor modified");
    System.out.println("PROBE border search ceiling and repeated detached components passed");
  }

  static void run(ServerLevel level) {
    new SupportProbe(level).run();
    new SupportProbe(level).borderLimit();
    // Capture isolated, interior blocks before decoration and check the same
    // positions after the normal generation pipeline promotes all chunks.
    var candidates = new java.util.ArrayList<BlockPos>();
    int active = 0;
    for (int i = 0; i < 16; i++) {
      var chunk =
          level.getChunk(
              88 + i % 4,
              -54 + i / 4,
              net.minecraft.world.level.chunk.status.ChunkStatus.SURFACE,
              true);
      if (Support.current(chunk) == null) continue;
      active++;

      for (int y = -1970; y < -74; y++)
        for (int x = 1; x < 15; x++)
          for (int z = 1; z < 15; z++) {
            var section = chunk.getSection(chunk.getSectionIndex(y));
            var block = section.getBlockState(x, y & 15, z);
            if (block.isAir()
                || !section.getBlockState(x - 1, y & 15, z).isAir()
                || !section.getBlockState(x + 1, y & 15, z).isAir()
                || !section.getBlockState(x, y & 15, z - 1).isAir()
                || !section.getBlockState(x, y & 15, z + 1).isAir()) continue;
            var p = chunk.getPos().getBlockAt(x, y, z);
            if (chunk.getBlockState(p.above()).isAir() && chunk.getBlockState(p.below()).isAir())
              candidates.add(p);
          }
    }
    int remaining = 0;
    for (int i = 0; i < 16; i++) level.getChunk(88 + i % 4, -54 + i / 4);
    for (var p : candidates) {
      if (level.getBlockState(p).isAir()) continue;
      boolean isolated = true;
      for (var d : net.minecraft.core.Direction.values())
        if (!level.getBlockState(p.relative(d)).isAir()) isolated = false;
      if (isolated) remaining++;
    }
    System.out.println(
        "PROBE natural support tracked="
            + active
            + " isolated before="
            + candidates.size()
            + " remaining="
            + remaining);
    require(active > 0 && remaining == 0, "natural support");
  }

  void run() {
    put(1, -1300, 2, AMETHYST_BLOCK);
    put(1, -1299, 2, AMETHYST_CLUSTER);
    put(4, -500, 2, SHROOMLIGHT);
    put(5, -500, 2, TUFF);
    put(5, -499, 2, STONE);
    put(5, -498, 2, WATER);
    put(7, -950, 8, LAVA);
    put(8, -950, 8, LAVA);
    put(7, -949, 8, STONE);
    put(9, -1024, 8, SHORT_GRASS);
    // Vertical support spanning sections, an overhang, hanging crystals and a suspended fall.
    c.setBlockState(new BlockPos(9, -1041, 9), STONE.defaultBlockState(), false);
    for (int y = -1040; y <= -1000; y++) put(9, y, 9, STONE);
    for (int x = 6; x <= 12; x++) put(x, -1000, 9, STONE);
    for (int y = -1001; y >= -1018; y--) put(6, y, 9, AMETHYST_BLOCK);
    put(11, -1001, 9, WATER);
    for (int y = -1002; y >= -1010; y--)
      put(11, y, 9, WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
    put(9, -999, 9, LAVA);
    // A diagonal contact alone is insufficient.
    put(5, -1019, 9, CALCITE);
    put(3, -1500, 3, TUFF);
    c.setBlockState(new BlockPos(3, -1500, 3), GOLD_BLOCK.defaultBlockState(), false);
    put(15, -810, 8, STONE);
    east.setBlockState(new BlockPos(16, -810, 8), STONE.defaultBlockState(), false);
    put(15, -900, 8, STONE);
    for (int x = 16; x <= 31; x++)
      east.setBlockState(new BlockPos(x, -900, 8), STONE.defaultBlockState(), false);
    Support.finish((x, z) -> x == 1 && z == 0 ? east : null, c);
    require(Support.current(c) == null, "retained tracking");
    expect(1, -1300, 2, AIR);
    expect(1, -1299, 2, AIR);
    expect(4, -500, 2, AIR);
    expect(5, -500, 2, AIR);
    expect(5, -499, 2, AIR);
    expect(5, -498, 2, AIR);
    expect(7, -950, 8, AIR);
    expect(8, -950, 8, AIR);
    expect(7, -949, 8, AIR);
    expect(9, -1024, 8, AIR);
    expect(5, -1019, 9, AIR);
    expect(6, -1018, 9, AMETHYST_BLOCK);
    expect(11, -1010, 9, WATER);
    expect(9, -999, 9, LAVA);
    expect(3, -1500, 3, GOLD_BLOCK);
    expect(15, -810, 8, AIR);
    expect(15, -900, 8, STONE);
    require(east.getBlockState(new BlockPos(16, -810, 8)).is(STONE), "altered neighbor");
    System.out.println(
        "PROBE terrain support, fluids, hanging formations, foreign edits and border checks"
            + " passed");
  }
}
