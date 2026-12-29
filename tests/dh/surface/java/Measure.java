package testfield;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.misc.IMutableBlockPosWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IBiomeWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import descenthorizons.SurfaceColumns;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.lang.reflect.Proxy;
import java.util.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

@Mod("fieldcheck")
public final class Measure {
  public Measure() {
    NeoForge.EVENT_BUS.addListener(this::measure);
  }

  private void measure(ServerStartedEvent event) {
    var level = event.getServer().overworld();
    var world = ServerLevelWrapper_neoforge.getWrapper(level);
    int min = level.getMinBuildHeight();
    System.out.println("SURFACE floor " + min);
    boolean active = SurfaceColumns.enabled(world);
    if (active != (min < -1000)) throw new AssertionError("wrong dimension selection");
    // The same wrapper, snapshot and light inputs, with the level hidden from
    // the companion so DH runs the original full-column path for comparison.
    boolean[] hide = {true};
    var reference =
        (ILevelWrapper)
            Proxy.newProxyInstance(
                getClass().getClassLoader(),
                new Class<?>[] {ILevelWrapper.class},
                (proxy, method, args) ->
                    hide[0] && method.getName().equals("getWrappedMcObject")
                        ? null
                        : method.invoke(world, args));
    if (SurfaceColumns.enabled(reference)) throw new AssertionError();
    try {
      var transformer =
          Class.forName(
              "com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer",
              false,
              getClass().getClassLoader());
      if (Arrays.stream(transformer.getDeclaredMethods())
          .noneMatch(m -> m.getName().contains("descentHorizons$view")))
        throw new AssertionError("cached hook missing");
    } catch (ReflectiveOperationException ex) {
      throw new AssertionError(ex);
    }
    int checked = 0, trimmed = 0;
    var clock = java.lang.management.ManagementFactory.getThreadMXBean();
    for (int k = -2; k < (min < -1000 ? 9 : 3); k++) {
      boolean wide =
          level.getChunkSource().getGenerator().getBiomeSource() instanceof descent.Strata s
              && s.size() == 1;
      int cx = k == 8 ? (wide ? -252 : -204) : k % 3, cz = k == 8 ? (wide ? 248 : 432) : k / 3;
      var chunk = level.getChunk(cx, cz);
      var wrapped =
          new ChunkWrapper_neoforge(chunk, world) {
            int lowest = 320;

            void visit(int y) {
              if (active && y < 0) throw new AssertionError("DH scanned " + y);
              lowest = Math.min(lowest, y);
            }

            @Override
            public IBlockStateWrapper getBlockState(int x, int y, int z) {
              visit(y);
              return super.getBlockState(x, y, z);
            }

            @Override
            public IBlockStateWrapper getBlockState(
                int x, int y, int z, IMutableBlockPosWrapper pos, IBlockStateWrapper last) {
              visit(y);
              return super.getBlockState(x, y, z, pos, last);
            }

            @Override
            public IBiomeWrapper getBiome(int x, int y, int z) {
              visit(y);
              return super.getBiome(x, y, z);
            }
          };
      hide[0] = true;
      var original = new ChunkWrapper_neoforge(chunk, reference);
      hide[0] = false;
      if (active
          && (wrapped.getMinNonEmptyHeight() != 0
              || wrapped.copy().getMinNonEmptyHeight() != 0
              || original.getMinNonEmptyHeight() >= 0
              || wrapped.getInclusiveMinBuildHeight() != min))
        throw new AssertionError("wrapper floor or storage origin");
      original.createDhHeightMaps();
      DhLightingEngine.INSTANCE.lightChunk(original, new ArrayList<>(List.of(original)), 15);
      if (active) {
        wrapped.getBlockBiomeHashCode();
        var lights =
            original.getWorldBlockLightPosList().stream().filter(v -> v.getY() >= 0).toList();
        if (!new HashSet<>(lights).equals(new HashSet<>(wrapped.getWorldBlockLightPosList())))
          throw new AssertionError("light sources");
      }
      wrapped.createDhHeightMaps();
      DhLightingEngine.INSTANCE.lightChunk(wrapped, new ArrayList<>(List.of(wrapped)), 15);
      FullDataSourceV2 data = null;
      long cpu = clock.getCurrentThreadCpuTime(), wall = System.nanoTime();
      for (int n = 0; n < 3; n++) data = FullDataSourceV2.createFromChunk(world, wrapped);
      wall = System.nanoTime() - wall;
      cpu = clock.getCurrentThreadCpuTime() - cpu;
      if (active && wrapped.lowest != 0) throw new AssertionError("Y zero missing");
      long originalTime = clock.getCurrentThreadCpuTime();
      FullDataSourceV2 old = null;
      for (int n = 0; n < 3; n++) old = FullDataSourceV2.createFromChunk(reference, original);
      originalTime = clock.getCurrentThreadCpuTime() - originalTime;
      int oldPoints = 0, omitted = 0;
      if (k == 8) {
        int deepestBed = 320;
        for (int x = 0; x < 16; x++)
          for (int z = 0; z < 16; z++)
            deepestBed =
                Math.min(
                    deepestBed,
                    wrapped
                        .getChunk()
                        .getHeight(
                            net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR, x, z));
        if (deepestBed > -1600) throw new AssertionError("actual trench missing " + deepestBed);
        System.out.println("REAL seabed " + deepestBed);
      }
      long hash = 1;
      int points = 0, deepest = 320;
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) {
          var col = data.getColumnAtRelPos((cx & 3) * 16 + x, (cz & 3) * 16 + z);
          if (col == null || col.isEmpty()) throw new AssertionError("empty");
          points += col.size();
          var raw = old.getColumnAtRelPos((cx & 3) * 16 + x, (cz & 3) * 16 + z);
          if (k == 0 && x == 0 && z == 0) checkRough(world, old, raw, min, active);
          oldPoints += raw.size();
          long[] saved = raw.toLongArray();
          var projected = active ? SurfaceColumns.view(raw, min) : raw;
          if (!Arrays.equals(saved, raw.toLongArray())) throw new AssertionError("mutated input");
          if (projected.size() < raw.size()) trimmed++;
          if (!active && !raw.equals(col)) throw new AssertionError("vanilla altered");
          if (active) {
            if (!SurfaceColumns.view(col, min).equals(col))
              throw new AssertionError("second pass changed output");
            checkSurface(old, projected, data, col, min, x, z);
            checked++;
          }
          long base = col.getLong(col.size() - 1);
          if (data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(base)).isLiquid()
              && FullDataPointUtil.getBottomY(base) == -min) omitted++;
          int previous = level.getMaxBuildHeight() + 1;
          boolean surface = true;
          int run = 0;
          for (int i = 0; i < col.size(); i++) {
            long p = col.getLong(i);
            int bottom = min + FullDataPointUtil.getBottomY(p),
                top = bottom + FullDataPointUtil.getHeight(p);
            if (top != previous || bottom >= top || bottom < min)
              throw new AssertionError("bad range " + bottom + " " + top + " " + previous);
            previous = bottom;
            int id = FullDataPointUtil.getId(p);
            var block = data.mapping.getBlockStateWrapper(id);
            if (!surface) continue;
            for (int y = top - 1; y >= bottom; y--) {
              hash = hash * 31 + y;
              hash = hash * 31 + block.getSerialString().hashCode();
              hash = hash * 31 + data.mapping.getBiomeWrapper(id).getSerialString().hashCode();
              hash =
                  hash * 31
                      + FullDataPointUtil.getSkyLight(p) * 16
                      + FullDataPointUtil.getBlockLight(p);
              deepest = Math.min(deepest, y);
            }
          }
          if (previous != (active ? 0 : min)) throw new AssertionError("base gap " + previous);
        }
      if (k == 8) {
        System.out.println("WATER omitted " + omitted + " of 256");
        if (omitted < 220) throw new AssertionError("too many deep floors " + omitted);
      }
      System.out.println(
          "SURFACE "
              + k
              + " "
              + points
              + " "
              + hash
              + " "
              + deepest
              + " "
              + wall / 3e6
              + " "
              + cpu / 3e6
              + " original "
              + oldPoints
              + " "
              + originalTime / 3e6);
    }
    if (active && trimmed == 0) throw new AssertionError("old cache untouched");
    System.out.println("CHECKED " + checked + " trimmed " + trimmed);
    System.out.println("FIELD done");
  }

  static void checkRough(
      ServerLevelWrapper_neoforge world,
      FullDataSourceV2 old,
      LongArrayList raw,
      int min,
      boolean active) {
    var generator =
        new com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge(
            (com.seibel.distanthorizons.core.level.IDhServerLevel) world.getDhLevel());
    var rough =
        new com.seibel
            .distanthorizons
            .common
            .wrappers
            .worldGeneration
            .DhRoughSurfaceGenerator_neoforge(world, generator);
    try {
      if (active) {
        var level = (net.minecraft.server.level.ServerLevel) world.getWrappedMcObject();
        boolean wide =
            ((descent.Strata) level.getChunkSource().getGenerator().getBiomeSource()).size() == 1;
        int cx = wide ? -252 : -204, cz = wide ? 248 : 432;
        boolean baseline = Boolean.getBoolean("descent.test.previous");
        for (int[] point : new int[][] {{cx, cz}, {832, 832}, {-496, -512}, {384, -720}}) {
          int x0 = point[0], z0 = point[1];
          var results = new java.util.concurrent.ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
          var start = System.nanoTime();
          generator
              .queueGenEvent(
                  x0,
                  z0,
                  4,
                  com.seibel
                      .distanthorizons
                      .api
                      .enums
                      .worldGeneration
                      .EDhApiDistantGeneratorMode
                      .FEATURES,
                  com.seibel
                      .distanthorizons
                      .api
                      .enums
                      .worldGeneration
                      .EDhApiWorldGenerationStep
                      .LIGHT,
                  com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil
                      .getWorldGenExecutor(),
                  c -> results.add((ChunkWrapper_neoforge) c))
              .orTimeout(70, java.util.concurrent.TimeUnit.SECONDS)
              .join();
          System.out.println(
              "TEMP generated " + results.size() + " in ms " + (System.nanoTime() - start) / 1e6);
          var sample =
              results.stream()
                  .filter(w -> w.getChunk().getPos().x == x0 && w.getChunk().getPos().z == z0)
                  .findFirst()
                  .orElseThrow();
          var chunk = sample.getChunk();
          int occupied = 0;
          for (int y = -2000; y < 0; y += 16)
            if (!chunk.getSection(chunk.getSectionIndex(y)).hasOnlyAir()) occupied++;
          if (!baseline && occupied > 0) {
            for (int sy = -125; sy < 0; sy++) {
              var sec = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
              if (sec.hasOnlyAir()) continue;
              var materials = new TreeMap<String, Integer>();
              for (int j = 0; j < 4096; j++) {
                var block = sec.getBlockState(j & 15, j >> 8, (j >> 4) & 15);
                if (!block.isAir())
                  materials.merge(
                      block.getBlock().toString() + " Y" + (sy * 16 + (j >> 8)), 1, Integer::sum);
              }
              System.out.println("TEMP residue " + sy + " " + materials);
            }
          }
          int water = 0;
          for (int y = 0; y < 63; y++) if (sample.getBlockState(8, y, 8).isLiquid()) water++;
          System.out.println(
              "TEMP deep sections " + occupied + " water " + water + " class " + chunk.getClass());
          if (results.size() != 16) throw new AssertionError("missing chunk");
          if (!baseline && (occupied != 0 || (cx == x0 && water != 63)))
            throw new AssertionError("temporary chunk");
          if (level.hasChunk(x0, z0)) throw new AssertionError("scratch chunk became real");
          long heights = 1;
          for (var temp :
              results.stream()
                  .sorted(Comparator.comparingLong(v -> v.getChunk().getPos().toLong()))
                  .toList()) {
            for (int x = 0; x < 16; x++)
              for (int z = 0; z < 16; z++) {
                int h =
                    temp.getChunk()
                        .getHeight(
                            net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                heights = heights * 31 + h;
              }
          }
          System.out.println("TEMP height hash " + x0 + " " + z0 + " " + heights);
        }
      }
      var finder =
          new com.seibel
              .distanthorizons
              .common
              .wrappers
              .worldGeneration
              .roughSurface
              .height
              .DhRoughSurfaceHeightFinder_neoforge(
              (net.minecraft.server.level.ServerLevel) world.getWrappedMcObject(),
              ((net.minecraft.server.level.ServerLevel) world.getWrappedMcObject())
                  .getChunkSource()
                  .randomState(),
              min,
              320);
      var bound = finder.getClass().getDeclaredField("minHeightInclusive");
      bound.setAccessible(true);
      if (bound.getInt(finder) != (active ? 0 : min))
        throw new AssertionError("rough scan minimum");
      finder.createThreadLocal();
      try {
        for (int x = -512; x <= 512; x += 8)
          if (finder.findYAboveSurface(x, 32) < (active ? 0 : min))
            throw new AssertionError("negative rough search");
        if (active) {
          int[] heights = new int[128 * 128];
          for (int n = 0; n < 2; n++) {
            long t0 = System.nanoTime();
            for (int j = 0; j < heights.length; j++) {
              int value = finder.findYAboveSurface((j % 128) * 8, (j / 128) * 8);
              if (n == 1 && value != heights[j]) throw new AssertionError("height changed");
              heights[j] = value;
            }
            System.out.println(
                "HEIGHT pass "
                    + n
                    + " hash "
                    + Arrays.hashCode(heights)
                    + " ms "
                    + (System.nanoTime() - t0) / 1e6);
          }
        }
      } finally {
        finder.removeThreadLocal();
      }
      var method =
          Arrays.stream(rough.getClass().getDeclaredMethods())
              .filter(m -> m.getName().equals("populateSurfaceWaterAir"))
              .findFirst()
              .orElseThrow();
      method.setAccessible(true);
      var spans =
          new ArrayList<com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint>();
      var id = FullDataPointUtil.getId(raw.getLong(raw.size() - 1));
      for (boolean cold : new boolean[] {false, true})
        for (int depth : new int[] {8, 15, 16, 48, 62, 63, 90}) {
          int water = 63 - min, ground = water - depth;
          method.invoke(
              rough,
              spans,
              water,
              ground,
              cold,
              old.mapping.getBlockStateWrapper(id),
              old.mapping.getBiomeWrapper(id),
              320 - min);

          if (spans.get(0).bottomYBlockPos != 0
              || spans.get(0).blockStateWrapper.isLiquid()
              || spans.get(0).topYBlockPos != ground)
            throw new AssertionError("rough " + depth + " " + spans);
        }
      System.out.println("ROUGH deep, shallow and ice passed");
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    } finally {
      rough.close();
      generator.close();
    }
  }

  static void checkSurface(
      FullDataSourceV2 original,
      LongArrayList expected,
      FullDataSourceV2 actual,
      LongArrayList col,
      int min,
      int x,
      int z) {
    if (expected.size() != col.size())
      throw new AssertionError(
          "span count " + expected.size() + " vs " + col.size() + " at " + x + "," + z);
    for (int i = 0; i < col.size(); i++) {
      long a = expected.getLong(i), b = col.getLong(i);
      int oa = FullDataPointUtil.getId(a), ob = FullDataPointUtil.getId(b);
      if (FullDataPointUtil.setId(a, ob) != b
          || !original
              .mapping
              .getBlockStateWrapper(oa)
              .equals(actual.mapping.getBlockStateWrapper(ob))
          || !original.mapping.getBiomeWrapper(oa).equals(actual.mapping.getBiomeWrapper(ob)))
        throw new AssertionError("different span " + i + " at " + x + "," + z);
    }
  }
}
