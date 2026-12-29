package testmod;

import java.util.Arrays;
import java.util.zip.CRC32C;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;

final class PerfProbe {
  private static volatile int sink;

  static void run(ServerLevel level) throws Exception {
    var crc = new CRC32C();
    var stable = new CRC32C();
    var ids =
        new java.util.IdentityHashMap<net.minecraft.world.level.block.state.BlockState, Integer>();
    var names = new java.util.TreeMap<String, Integer>();
    long count = 0;
    long start = System.nanoTime();
    for (int i = 0; i < 16; i++) {
      int x = 88 + i % 4, z = -54 + i / 4;
      var c = level.getChunk(x, z, ChunkStatus.SURFACE, true);
      for (var s : c.getSections()) {
        for (int j = 0; j < 4096; j++) {
          var state = s.getBlockState(j & 15, j >> 8, (j >> 4) & 15);
          int id = Block.getId(state);
          add(crc, id);
          // Runtime registry ids can move when another block is registered.
          add(
              stable,
              ids.computeIfAbsent(
                  state,
                  v -> {
                    String label = v.toString();
                    names.put(label, Block.getId(v));
                    return label.hashCode();
                  }));
          count++;
        }
        for (int j = 0; j < 64; j++) {
          int key =
              s.getNoiseBiome(j & 3, j >> 4, (j >> 2) & 3)
                  .unwrapKey()
                  .orElseThrow()
                  .location()
                  .toString()
                  .hashCode();
          add(stable, key);
          add(crc, key);
        }
      }
    }
    System.out.println("PROBE terrain " + count + " blocks and biomes CRC32C " + crc.getValue());
    System.out.println("PROBE surface elapsed ms " + (System.nanoTime() - start) / 1e6);
    System.out.println("PROBE state names and biomes CRC32C " + stable.getValue());
    if (Boolean.getBoolean("descentprobe.palette"))
      names.forEach((name, id) -> System.out.println("PALETTE " + id + " " + name));
    var chunk = level.getChunk(0, 0);
    StorageProbe.check(level, chunk);
    StorageProbe.check(level, level.getChunk(1, 0));
    long[] samples = new long[9];
    for (int i = -4; i < samples.length; i++) {
      long t = System.nanoTime();
      for (int j = 0; j < 24; j++) sink = ChunkSerializer.write(level, chunk).size();
      if (i >= 0) samples[i] = System.nanoTime() - t;
    }
    Arrays.sort(samples);
    System.out.println("PROBE median save encoding ms " + samples[4] / 24e6);
    LightProbe.run(level);
    PerfChecks.run(level);
    SupportProbe.run(level);
    RegionColumnProbe.run();
  }

  private static void add(CRC32C c, int id) {
    c.update(id);
    c.update(id >>> 8);
    c.update(id >>> 16);
    c.update(id >>> 24);
  }
}
