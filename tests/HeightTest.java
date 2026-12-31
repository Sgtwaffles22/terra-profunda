package testfield;

import descenthorizons.ScratchHeights;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;

/** Test fixture for a disposable NeoForge world using the deep preset with DH present. */
public class HeightTest {
  public static void run(ServerLevel level) {
    var chunk =
        new ProtoChunk(
            new ChunkPos(-9, 3),
            UpgradeData.EMPTY,
            level,
            level.registryAccess().registryOrThrow(Registries.BIOME),
            null);
    var types = EnumSet.allOf(Heightmap.Types.class);
    if (ScratchHeights.prime(level, chunk, types))
      throw new AssertionError("Empty chunk needs fallback");
    var blocks =
        List.of(
            Blocks.WATER,
            Blocks.AIR,
            Blocks.ICE,
            Blocks.CAVE_AIR,
            Blocks.KELP,
            Blocks.STONE,
            Blocks.OAK_LEAVES,
            Blocks.LAVA);
    var random = new Random(413);
    for (int y = -1601; y < 63; y++) {
      var section = chunk.getSection(chunk.getSectionIndex(y));
      for (int i = 0; i < 256; i++)
        section.setBlockState(
            i & 15,
            y & 15,
            i >> 4,
            (y == -1601 ? Blocks.SAND : Blocks.WATER).defaultBlockState(),
            false);
    }
    for (int round = 0; round < 12; round++) {
      if (round > 0)
        for (int i = 0; i < 200; i++) {
          int y = 70 - random.nextInt(1671);
          chunk
              .getSection(chunk.getSectionIndex(y))
              .setBlockState(
                  i & 15,
                  y & 15,
                  i >> 4,
                  blocks.get(random.nextInt(blocks.size())).defaultBlockState(),
                  false);
        }
      Heightmap.primeHeightmaps(chunk, types);
      var reference = new EnumMap<Heightmap.Types, long[]>(Heightmap.Types.class);
      for (var type : types) {
        var raw = chunk.getOrCreateHeightmapUnprimed(type).getRawData();
        reference.put(type, raw.clone());
        Arrays.fill(raw, 0);
      }
      if (!ScratchHeights.prime(level, chunk, types)) throw new AssertionError("missing map");
      for (var type : types)
        if (!Arrays.equals(
            reference.get(type), chunk.getOrCreateHeightmapUnprimed(type).getRawData()))
          throw new AssertionError(type + " in round " + round);
    }
    System.out.println("RESULT matched " + 12 * 256 * types.size() + " native heightmap entries");
  }
}
