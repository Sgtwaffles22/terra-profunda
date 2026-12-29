package testfield;

import com.seibel.distanthorizons.api.enums.worldGeneration.*;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.*;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import net.minecraft.server.level.ServerLevel;

/**
 * Optional, isolated DH benchmark. Compare builds on fresh copies of the same seed. Batch -1 warms
 * up the JVM and is excluded from throughput figures.
 */
final class Speed {
  // Compare one digest per chunk across disposable runs. DH assigns mapping IDs
  // locally, so include the serialized block and biome rather than the ID.
  private static void digest(FullDataSourceV2 full, net.minecraft.world.level.ChunkPos pos) {
    try {
      var sha = java.security.MessageDigest.getInstance("SHA-256");
      try (var bytes =
          new java.io.DataOutputStream(
              new java.security.DigestOutputStream(java.io.OutputStream.nullOutputStream(), sha))) {
        for (int x = 0; x < 16; x++)
          for (int z = 0; z < 16; z++) {
            var col = full.getColumnAtRelPos((pos.x & 3) * 16 + x, (pos.z & 3) * 16 + z);
            bytes.writeInt(col.size());
            for (long span : col) {
              int id = FullDataPointUtil.getId(span);
              bytes.writeLong(FullDataPointUtil.setId(span, 0));
              bytes.writeUTF(full.mapping.getBlockStateWrapper(id).getSerialString());
              bytes.writeUTF(full.mapping.getBiomeWrapper(id).getSerialString());
            }
          }
      }
      System.out.println(
          "DIGEST " + pos.x + " " + pos.z + " " + java.util.HexFormat.of().formatHex(sha.digest()));
    } catch (java.io.IOException | java.security.NoSuchAlgorithmException e) {
      throw new AssertionError(e);
    }
  }

  static void run(ServerLevel l) {
    if (!(l.getChunkSource().getGenerator().getBiomeSource() instanceof descent.Strata profile)
        || profile.size() != 1) throw new AssertionError("requires Large Oceans");
    var w = ServerLevelWrapper_neoforge.getWrapper(l);
    var gen =
        new DhChunkGenerator_neoforge(
            (com.seibel.distanthorizons.core.level.IDhServerLevel) w.getDhLevel());
    var rough = new DhRoughSurfaceGenerator_neoforge(w, gen);
    var finder =
        new com.seibel
            .distanthorizons
            .common
            .wrappers
            .worldGeneration
            .roughSurface
            .height
            .DhRoughSurfaceHeightFinder_neoforge(
            l, l.getChunkSource().randomState(), l.getMinBuildHeight(), l.getMaxBuildHeight());
    System.out.println(
        "RESULT caveless " + finder.usingCavelessDensity + " min=" + l.getMinBuildHeight());
    var clock = java.lang.management.ManagementFactory.getThreadMXBean();
    try {
      if (!Boolean.getBoolean("descent.detailOnly"))
        for (int batch = -1; batch < 3; batch++) {
          for (int d : new int[] {4, 3, 2, 1}) {
            long elapsed = 0, cpu = 0, hash = 1;
            int n = batch == -1 ? 4 : 16;
            int size = 4 << d;
            for (int i = 0; i < n; i++) {
              int x = (batch == -1 ? -32 : (-64 / size) + 4 * (batch - 1)) + i % 4 - 2,
                  z = (32 / size) + i / 4 - 2;
              var data = FullDataSourceV2.createEmpty(DhSectionPos.encode((byte) (d + 6), x, z));
              int[] calls = {0};
              long c = clock.getCurrentThreadCpuTime(), t = System.nanoTime();
              rough.generateSurface(
                  x * size,
                  z * size,
                  size,
                  size,
                  (byte) d,
                  data,
                  EDhApiDistantGeneratorMode.FEATURES,
                  a -> calls[0]++);
              elapsed += System.nanoTime() - t;
              cpu += clock.getCurrentThreadCpuTime() - c;
              if (calls[0] != 1) throw new AssertionError("callback");
              for (int a = 0; a < 64; a++)
                for (int b = 0; b < 64; b++) {
                  var col = data.getColumnAtRelPos(a, b);
                  if (col == null || col.isEmpty()) throw new AssertionError("column");
                  long point = 0;
                  for (long v : col)
                    if (!data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(v)).isAir()) {
                      point = v;
                      break;
                    }
                  if (point == 0) throw new AssertionError("all air rough");
                  hash =
                      hash * 31
                          + FullDataPointUtil.getBottomY(point)
                          + FullDataPointUtil.getHeight(point);
                }
              data.close();
            }
            System.out.println(
                "RESULT surface "
                    + batch
                    + " "
                    + d
                    + " "
                    + n
                    + " "
                    + elapsed / 1e6
                    + " "
                    + cpu / 1e6
                    + " "
                    + hash);
          }
        }
      for (int batch = -1; batch < 3; batch++) {
        long elapsed = 0;
        int count = 0;
        long conversion = 0;
        int columns = 0;
        long lum = 0;
        int spans = 0;
        for (int i = 0; i < (batch < 0 ? 2 : 5); i++) {
          int x = -108 + batch * 32 + i * 4, z = 64;
          var res = new java.util.concurrent.ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
          long t = System.nanoTime();
          gen.queueGenEvent(
                  x,
                  z,
                  4,
                  EDhApiDistantGeneratorMode.FEATURES,
                  EDhApiWorldGenerationStep.LIGHT,
                  ThreadPoolUtil.getWorldGenExecutor(),
                  c -> res.add((ChunkWrapper_neoforge) c))
              .orTimeout(55, java.util.concurrent.TimeUnit.SECONDS)
              .join();
          elapsed += System.nanoTime() - t;
          if (res.size() != 16) throw new AssertionError("missing detail " + res.size());
          count += res.size();
          for (var c : res) {
            long start = System.nanoTime();
            var full = FullDataSourceV2.createFromChunk(w, c);
            conversion += System.nanoTime() - start;
            int ox = 16 * (c.getChunk().getPos().x & 3), oz = 16 * (c.getChunk().getPos().z & 3);
            for (int a = 0; a < 16; a++)
              for (int b = 0; b < 16; b++) {
                var col = full.getColumnAtRelPos(ox + a, oz + b);
                if (col == null || col.isEmpty()) throw new AssertionError("no detail");
                for (long v : col) {
                  lum += FullDataPointUtil.setId(v, 0);
                  spans++;
                }
                for (long v : col)
                  if (!full.mapping.getBlockStateWrapper(FullDataPointUtil.getId(v)).isAir()) {
                    columns++;
                    break;
                  }
              }
            if (Boolean.getBoolean("descent.verifyDetail")) digest(full, c.getChunk().getPos());
            full.close();
          }
        }
        if (columns != count * 256) throw new AssertionError("blank");
        System.out.println(
            "RESULT detail "
                + batch
                + " "
                + count
                + " "
                + elapsed / 1e6
                + " "
                + conversion / 1e6
                + " "
                + columns
                + " "
                + spans
                + " "
                + lum);
      }
    } finally {
      rough.close();
      gen.close();
    }
  }
}
