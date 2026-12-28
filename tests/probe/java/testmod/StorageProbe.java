package testmod;

import static testmod.Probe.require;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

final class StorageProbe {
  static void check(ServerLevel level) {
    check(level, level.getChunk(0, 0));
  }

  static void check(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk source) {
    var info = new RegionStorageInfo("probe", level.dimension(), "chunk");

    var tag = ChunkSerializer.write(level, source);
    var copy = ChunkSerializer.read(level, level.getPoiManager(), info, source.getPos(), tag);
    for (int i = 0; i < source.getSections().length; i++) {
      var old = source.getSection(i);
      var restored = copy.getSection(i);
      require(old.hasOnlyAir() == restored.hasOnlyAir(), "section occupancy " + i);
      for (int j = 0; j < 64; j++)
        require(
            old.getNoiseBiome(j & 3, j >> 4, (j >> 2) & 3)
                .equals(restored.getNoiseBiome(j & 3, j >> 4, (j >> 2) & 3)),
            "saved biome");
      for (int j = 0; j < 4096; j++)
        require(
            old.getBlockState(j & 15, j >> 8, (j >> 4) & 15)
                == restored.getBlockState(j & 15, j >> 8, (j >> 4) & 15),
            "saved state");
    }
    System.out.println(
        "PROBE chunk NBT round trip: all "
            + source.getSections().length
            + " sections, block states and biomes");
  }
}
