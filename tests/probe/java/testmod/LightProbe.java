package testmod;

import static testmod.Probe.require;

import descent.LightColumns;
import java.lang.management.ManagementFactory;
import java.util.*;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.lighting.*;

final class LightProbe {
  private static final class Blocks extends BlockLightSectionStorage {
    Blocks(LightChunkGetter chunks) {
      super(chunks);
    }

    void set(long pos, DataLayer value) {
      if (value == null) updatingSectionData.removeLayer(pos);
      else updatingSectionData.setLayer(pos, value);
      changedSections.add(pos);
    }

    DataLayerStorageMap<?> publish() {
      updatingSectionData.clearCache();
      swapSectionMap();
      return visibleSectionData;
    }

    void change(long pos) {
      changedSections.add(pos);
      updatingSectionData.copyDataLayer(pos).fill(11);
    }
  }

  private static final class Sky extends SkyLightSectionStorage {
    Sky(LightChunkGetter chunks) {
      super(chunks);
    }

    DataLayerStorageMap<?> set(long pos, DataLayer value) {
      if (value == null) {
        updatingSectionData.removeLayer(pos);
        onNodeRemoved(pos);
      } else {
        updatingSectionData.setLayer(pos, value);
        onNodeAdded(pos);
      }
      updatingSectionData.clearCache();
      changedSections.add(pos);
      swapSectionMap();
      return visibleSectionData;
    }

    int sample(long pos) {
      return getLightValue(pos);
    }
  }

  static void run(ServerLevel level) throws ReflectiveOperationException {
    var source = level.getChunkSource();
    var sky = new Sky(source);
    long high = SectionPos.asLong(-4, 20, 6),
        low = SectionPos.asLong(-4, level.getMinSection() - 1, 6);
    var saved = sky.set(high, new DataLayer(3));
    var second = sky.set(low, new DataLayer(4));
    require(sky.sample(SectionPos.of(high).origin().asLong()) == 3, "sky top");
    require(sky.sample(SectionPos.of(low).origin().asLong()) == 4, "sky bottom");
    require(
        !sky.set(high, null).hasLayer(high) && second.hasLayer(high) && !saved.hasLayer(low),
        "sky removal");
    require(sky.sample(SectionPos.of(high).origin().asLong()) == 15, "sky metadata");
    var field = DataLayerStorageMap.class.getDeclaredField("map");
    field.setAccessible(true);
    require(
        field.get(saved).getClass().getName().startsWith("descent.") == LightColumns.ENABLED,
        "sky injection");
    var blocks = new Blocks(source);
    long zero = SectionPos.asLong(0, 0, 0);
    blocks.set(zero, new DataLayer(1));
    var first = blocks.publish();
    blocks.change(zero);
    var next = blocks.publish();
    require(
        first.getLayer(zero).get(0, 0, 0) == 1 && next.getLayer(zero).get(0, 0, 0) == 11,
        "copy-on-write");
    blocks.set(zero, null);
    require(!blocks.publish().hasLayer(zero), "last layer");
    blocks.set(high, new DataLayer(7));
    blocks.publish();
    long outside = SectionPos.asLong(-4, 21, 6);
    blocks.set(outside, new DataLayer(8));
    require(blocks.publish().hasLayer(outside), "out of bounds fallback");
    blocks.set(outside, null);
    var clean = blocks.publish();
    require(clean.hasLayer(high) && !clean.hasLayer(outside), "fallback recovery");
    blocks = new Blocks(source);
    for (int x = -12; x <= 12; x++)
      for (int z = -12; z <= 12; z++)
        for (int y = level.getMinSection(); y < 20; y++)
          blocks.set(SectionPos.asLong(x, y, z), new DataLayer(2));
    var old = blocks.publish();
    require(
        field.get(old).getClass().getName().startsWith("descent.") == LightColumns.ENABLED,
        "block injection");
    var bean = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    long thread = Thread.currentThread().threadId();
    long[] times = new long[160];
    long bytes = 0;
    for (int i = -40; i < times.length; i++) {
      int x = Math.floorMod(i, 25) - 12, z = Math.floorMod(i, 23) - 11;
      long key = SectionPos.asLong(x, -50, z);
      DataLayer prior = old.getLayer(key);
      for (int y = level.getMinSection(); y < 20; y++)
        blocks.set(SectionPos.asLong(x, y, z), new DataLayer(i & 15));
      long mem = bean.getThreadAllocatedBytes(thread);
      long start = System.nanoTime();
      var view = blocks.publish();
      long end = System.nanoTime();
      if (i >= 0) {
        bytes += bean.getThreadAllocatedBytes(thread) - mem;
        times[i] = end - start;
      }
      require(
          view.getLayer(key).get(0, 0, 0) == (i & 15)
              && prior == old.getLayer(key)
              && prior != view.getLayer(key),
          "mutable light index");
      old = view;
    }
    var flat = old.copy();
    for (int x = -12; x <= 12; x++)
      for (int z = -12; z <= 12; z++)
        for (int y = level.getMinSection(); y < 20; y++) {
          long key = SectionPos.asLong(x, y, z);
          require(
              flat.getLayer(key) != null && flat.getLayer(key) == old.getLayer(key),
              "materialized snapshot");
        }
    Arrays.sort(times);
    System.out.printf(
        Locale.ROOT,
        "PROBE lighting enabled %s bytes %d median %.4f ms p95 %.4f ms%n",
        LightColumns.ENABLED,
        bytes / times.length,
        (times[79] + times[80]) / 2e6,
        times[151] / 1e6);
  }
}
