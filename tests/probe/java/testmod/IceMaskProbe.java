package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.OceanMask;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

/** An iceberg can be well off the viewing ray but directly above the ray's far end. */
final class IceMaskProbe {
  private static void put(LevelChunk c, int x, int y, int z, Block block) {
    c.getSection(c.getSectionIndex(y)).setBlockState(x, y & 15, z, block.defaultBlockState(), false);
  }

  private static boolean covered(OceanMask mask, int layer, int x, int z) {
    int[] hits = {0};
    mask.emit(layer, -16, -16, (a, b, u, v) -> {
      if (x - 16 >= a && x - 16 < u && z - 16 >= b && z - 16 < v) ++hits[0];
    });
    require(hits[0] <= 1, "overlapping ocean faces");
    return hits[0] == 1;
  }

  static void run(ServerLevel level) {
    var c = new LevelChunk(level, new ChunkPos(-1, -1));
    var biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
    var ocean = biomes.getHolderOrThrow(Biomes.DEEP_FROZEN_OCEAN);
    var surface = c.getSection(c.getSectionIndex(62));
    surface.fillBiomesFromNoise((x, y, z, sampler) -> ocean, null, -4, 12, -4);
    for (int y = -98; y <= 62; ++y)
      for (int z = 0; z < 16; ++z)
        for (int x = 0; x < 16; ++x) put(c, x, y, z, WATER);
    var open = OceanMask.scan(c);
    require(open == OceanMask.FULL, "open water lost culling");
    // Scattered submerged ice with several pockets of water, including a magma inclusion.
    for (int y = 42; y <= 62; ++y)
      if (y != 46 && y != 47 && y != 50 && y != 53 && y != 55)
        put(c, 0, y, 15, PACKED_ICE);
    put(c, 0, 43, 15, MAGMA_BLOCK);
    put(c, 15, 60, 0, BLUE_ICE);
    put(c, 8, 62, 8, ICE);
    put(c, 5, 41, 7, FROSTED_ICE);
    var frozen = OceanMask.scan(c);
    require(covered(frozen, 0, 0, 15), "deep sky visible through the iceberg footprint");
    require(frozen != open && !open.same(frozen) && !frozen.same(open), "ice enabled culling");
    require(frozen.same(OceanMask.scan(c)), "stable ice invalidated the mask");
    for (int depth : new int[]{48, 96, 160}) {
      var view = new OceanMask.Visibility(depth, 100);
      var mask = OceanMask.scan(c, view);
      for (int layer = 0; layer < OceanMask.LAYERS; ++layer)
        for (int z = 0; z < 16; ++z)
          for (int x = 0; x < 16; ++x)
            require(covered(mask, layer, x, z), "open water below ice at " + view.y(layer));
    }
    // Never draw in the ice itself. Start again in water and stop at the first real gap.
    put(c, 8, 14, 8, BLUE_ICE);
    var deepIce = OceanMask.scan(c);
    require(!covered(deepIce, 9, 8, 8) && covered(deepIce, 8, 8, 8), "submerged ice surface");
    for (var stop : new Block[]{STONE, AIR, LAVA, OAK_PLANKS, MAGMA_BLOCK}) {
      put(c, 8, 11, 8, stop);
      var gap = OceanMask.scan(c);
      require(!covered(gap, 0, 8, 8) && covered(gap, 0, 9, 8), "hidden gap under ice " + stop);
    }
    put(c, 8, 11, 8, WATER);
    put(c, 8, -2, 8, PACKED_ICE);
    require(!covered(OceanMask.scan(c), 0, 8, 8), "deep cave ice treated as surface ice");
    put(c, 8, -2, 8, WATER);
    require(deepIce.same(OceanMask.scan(c)), "water did not recover");
    var river = biomes.getHolderOrThrow(Biomes.RIVER);
    surface.fillBiomesFromNoise((x, y, z, sampler) -> river, null, -4, 12, -4);
    require(OceanMask.scan(c) == OceanMask.EMPTY, "frozen cover leaked into river");
    require(OceanMask.above(63.85, true) && OceanMask.above(75.62, true)
        && !OceanMask.above(62.5, false), "boat, flight or dive camera");
    System.out.println("PROBE iceberg mask, 3 depths, all ice types, real gaps, culling, river and dive passed");
  }
}
