package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.client.DiveColumn;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;

final class DiveColumnProbe {
  static void run(ServerLevel level) {
    var chunk = new net.minecraft.world.level.chunk.LevelChunk(level, new net.minecraft.world.level.ChunkPos(-2, 0));
    int sea = level.getSeaLevel();
    var tip = new BlockPos(-17, -1610, 13);
    var registry = level.registryAccess().registryOrThrow(Registries.BIOME);
    var deep = registry.getHolderOrThrow(Biomes.DEEP_OCEAN);
    var river = registry.getHolderOrThrow(Biomes.RIVER);
    var frozen = registry.getHolderOrThrow(Biomes.FROZEN_OCEAN);
    var surface = chunk.getSection(chunk.getSectionIndex(sea - 1));
    for (int y = tip.getY(); y < sea; y++)
      chunk.getSection(chunk.getSectionIndex(y)).setBlockState(15, y & 15, 13, WATER.defaultBlockState(), false);
    surface.fillBiomesFromNoise((x, y, z, sampler) -> x == -5 && z == 3 ? deep : river, null, -8, 12, 0);
    require(DiveColumn.open(chunk, tip, sea), "negative ocean column");
    require(!DiveColumn.open(null, tip, sea), "missing chunk");
    require(!DiveColumn.open(chunk, tip.atY(sea), sea), "dry");
    require(!DiveColumn.open(chunk, tip.atY(-2033), sea), "out of bounds");
    surface.setBlockState(15, 13, 13, KELP.defaultBlockState(), false);
    require(DiveColumn.open(chunk, tip, sea), "kelp obstructed water");
    surface.fillBiomesFromNoise((x,y,z,s) -> river, null, -8, 12, 0);
    require(!DiveColumn.open(chunk, tip, sea), "river entered ocean mode");
    surface.fillBiomesFromNoise((x,y,z,s) -> frozen, null, -8, 12, 0);
    surface.setBlockState(15, 14, 13, PACKED_ICE.defaultBlockState(), false);
    require(DiveColumn.open(chunk, tip, sea), "ice cap");
    for (int y : new int[]{-1609, -1441, -1440, -64, -1, 0, 15, 16, 33}) {
      var section = chunk.getSection(chunk.getSectionIndex(y));
      for (var cover : new net.minecraft.world.level.block.Block[]{STONE, AIR, LAVA, OAK_PLANKS}) {
        section.setBlockState(15, y & 15, 13, cover.defaultBlockState(), false);
        require(!DiveColumn.open(chunk, tip, sea), "roof, air or fluid break at " + y);
        require(DiveColumn.open(chunk, tip.atY(y + 1), sea), "ocean over roof at " + y);
      }
      section.setBlockState(15, y & 15, 13, WATER.defaultBlockState(), false);
    }
    require(DiveColumn.open(chunk, tip, sea), "opened column did not recover");
    System.out.println("PROBE dive 1673 water blocks, ice cap, kelp, river, unloaded terrain and 36 interruptions passed");
  }
}
