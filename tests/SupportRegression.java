package testmod;

import static net.minecraft.world.level.block.Blocks.*;

import descent.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;

/** Run with a fresh deep world on the server thread. */
public final class SupportRegression {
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

  SupportRegression(ServerLevel level) {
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

  void seam() {
    // A single spur by the last rows cannot hold an otherwise detached wall up.
    for (int z = 1; z <= 14; z++) for (int y = -1720; y <= -250; y++) put(15, y, z, STONE);
    east.setBlockState(new BlockPos(16, -300, 14), STONE.defaultBlockState(), false);
    c.setBlockState(new BlockPos(3, -521, 6), WATER.defaultBlockState(), false);
    put(3, -520, 6, WATER);
    for (int x = 6; x < 10; x++) {
      Block liquid = x < 8 ? WATER : LAVA;
      c.setBlockState(new BlockPos(x, -500, 8), STONE.defaultBlockState(), false);
      for (int y = -516; y < -500; y++)
        put(x, y, 8, liquid.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
      if ((x & 1) != 0) put(x, -501, 8, liquid);
    }
    // A broad detached slab spanning two chunks exceeds the old 8192-cell cap.
    for (int y = -1500; y < -800; y++)
      for (int z = 1; z < 15; z++)
        east.setBlockState(new BlockPos(16, y, z), STONE.defaultBlockState(), false);
    Support.finish((x, z) -> x == 1 && z == 0 ? east : null, c);
    expect(15, -300, 14, AIR);
    expect(15, -1720, 1, AIR);
    expect(3, -521, 6, WATER);
    expect(3, -520, 6, AIR);
    for (int y = -516; y < -500; y++) {
      expect(6, y, 8, AIR);
      expect(7, y, 8, WATER);
      expect(8, y, 8, AIR);
      expect(9, y, 8, LAVA);
    }
    System.out.println("PROBE detached long wall with isolated spur and ungrounded water passed");
  }

  public static void run(ServerLevel level) {
    new SupportRegression(level).seam();
  }

  private static void require(boolean ok, String reason) {
    if (!ok) throw new AssertionError(reason);
  }
}
