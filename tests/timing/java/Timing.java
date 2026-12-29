package testtiming;

import java.io.*;
import java.util.*;
import java.util.zip.CRC32C;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Only for disposable Hadal Depths servers on seed 42. Never packaged with the mod. */
@Mod("descentbenchmark")
public final class Timing {
  private int frames;

  public Timing() {
    NeoForge.EVENT_BUS.addListener(this::tick);
  }

  private void tick(ServerTickEvent.Post e) {
    if (++frames != 180) return;
    var server = e.getServer();
    var l = server.overworld();
    if (l.getSeed() != 42
        || l.getMinBuildHeight() != -2032
        || !server.getPlayerList().getPlayers().isEmpty())
      throw new AssertionError("Use an empty disposable benchmark server on Hadal Depths seed 42");
    long[] idle = server.getTickTimesNanos().clone();
    Arrays.sort(idle);
    if (idle.length != 100 || idle[0] <= 0) throw new AssertionError("tick ring");
    System.out.println("TIMING idle median/p95 in ms " + idle[49] / 1e6 + " " + idle[94] / 1e6);
    l.getChunk(-128, 128);
    var chunks = new ArrayList<LevelChunk>(36);
    long start = System.nanoTime();
    for (int x = -55; x < -49; x++)
      for (int z = -61; z < -55; z++) {
        if (l.getChunkSource().getChunkNow(x, z) != null)
          throw new AssertionError("already present");
        chunks.add(l.getChunk(x, z));
      }
    System.out.println("TIMING 36 full chunks elapsed ms " + (System.nanoTime() - start) / 1e6);
    var codes = new IdentityHashMap<BlockState, Integer>();
    var crc = new CRC32C();
    int count = 0, relics = 0;
    for (var c : chunks)
      for (var s : c.getSections()) {
        for (int j = 0; j < 4096; j++) {
          var block = s.getBlockState(j & 15, j >> 8, (j >> 4) & 15);
          int key =
              codes.computeIfAbsent(
                  block,
                  b -> {
                    if (b.isAir()) return 0;
                    var id = BuiltInRegistries.BLOCK.getKey(b.getBlock());
                    if (id.getNamespace().equals("descent") && id.getPath().endsWith("_cache"))
                      return -1;
                    return b.toString().hashCode();
                  });
          if (key == -1) {
            relics++;
            key = 0;
          }
          add(crc, key);
          count++;
        }
        for (int j = 0; j < 64; j++)
          add(
              crc,
              s.getNoiseBiome(j & 3, j >> 4, (j >> 2) & 3)
                  .unwrapKey()
                  .orElseThrow()
                  .location()
                  .toString()
                  .hashCode());
      }
    System.out.println(
        "TIMING "
            + count
            + " blocks, normalised terrain CRC32C "
            + crc.getValue()
            + " caches "
            + relics);
    if (Boolean.getBoolean("descent.timing.snapshot")) snapshot(chunks);
    System.out.println("TIMING done");
  }

  /** Optional full comparison of every state and biome before any world tick can alter them. */
  private static void snapshot(List<LevelChunk> chunks) {
    var palette = new LinkedHashMap<String, Integer>();
    var states = new IdentityHashMap<BlockState, Integer>();
    try (var file =
        new DataOutputStream(
            new BufferedOutputStream(
                new GZIPOutputStream(new FileOutputStream("states.bin.gz"))))) {
      for (var c : chunks)
        for (var s : c.getSections()) {
          for (int j = 0; j < 4096; j++) {
            var b = s.getBlockState(j & 15, j >> 8, (j >> 4) & 15);
            int id =
                states.computeIfAbsent(
                    b,
                    state -> palette.computeIfAbsent(state.toString(), ignored -> palette.size()));
            file.writeShort(id);
          }
          for (int j = 0; j < 64; j++) {
            var biome =
                s.getNoiseBiome(j & 3, j >> 4, (j >> 2) & 3)
                    .unwrapKey()
                    .orElseThrow()
                    .location()
                    .toString();
            file.writeShort(palette.computeIfAbsent(biome, ignored -> palette.size()));
          }
        }
      if (palette.size() > 65535) throw new AssertionError("palette overflow");
      java.nio.file.Files.write(java.nio.file.Path.of("palette.txt"), palette.keySet());
    } catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
  }

  private static void add(CRC32C crc, int i) {
    crc.update(i);
    crc.update(i >>> 8);
    crc.update(i >>> 16);
    crc.update(i >>> 24);
  }
}
