package testfield;

import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhRoughSurfaceGenerator_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import descenthorizons.LodLookups;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** In-memory fixtures and an opt-in comparison on a disposable server. */
final class OceanCheck {
  static void verifyWater(ChunkWrapper_neoforge fixture) {
    var chunk = fixture.getChunk();
    var section = chunk.getSection(chunk.getSectionIndex(-1));
    if (!LodLookups.uniformWater(section)) throw new AssertionError("missed source water");
    // Last cell protects against a probe based on corners or a small random sample.
    var original = section.getBlockState(15, 15, 15);
    for (var block : List.of(Blocks.AIR, Blocks.STONE, Blocks.KELP, Blocks.LAVA)) {
      section.setBlockState(15, 15, 15, block.defaultBlockState());
      if (LodLookups.uniformWater(section)) throw new AssertionError("mixed section " + block);
    }
    section.setBlockState(15, 15, 15, original);
    if (!LodLookups.uniformWater(section)) throw new AssertionError("stale palette");
    System.out.println("RESULT verified water, dry gap, rock, kelp, lava, restored palette");
  }

  static void compare(ServerLevelWrapper_neoforge world, ChunkWrapper_neoforge sample) {
    var chunk = sample.getChunk();
    // The exact-class guard delegates subclasses to DH. Use the same blocks and
    // identical one-chunk lighting on both sides, including negative heights.
    var actual = new ChunkWrapper_neoforge(chunk, world);
    var reference = new ChunkWrapper_neoforge(chunk, world) {};
    for (var wrapper : List.of(actual, reference)) {
      wrapper.createDhHeightMaps();
      DhLightingEngine.INSTANCE.lightChunk(wrapper, new ArrayList<>(List.of(wrapper)), 15);
    }
    int ox = (chunk.getPos().x & 3) * 16, oz = (chunk.getPos().z & 3) * 16;
    var a = FullDataSourceV2.createFromChunk(world, actual);
    var b = FullDataSourceV2.createFromChunk(world, reference);
    try {
      for (int x = ox; x < ox + 16; ++x)
        for (int z = oz; z < oz + 16; ++z) {
          var col = a.getColumnAtRelPos(x, z);
          if (col == null || col.isEmpty() || !col.equals(b.getColumnAtRelPos(x, z)))
            throw new AssertionError("DH span or light mismatch at " + x + "," + z);
          for (long span : col) {
            int id = FullDataPointUtil.getId(span);
            if (!a.mapping.getBlockStateWrapper(id).equals(b.mapping.getBlockStateWrapper(id))
                || !a.mapping.getBiomeWrapper(id).equals(b.mapping.getBiomeWrapper(id)))
              throw new AssertionError("DH palette mismatch");
          }
        }
    } finally {
      a.close();
      b.close();
    }
  }

  private static ChunkPos chooseCoast(ServerLevel level) {
    // Optional aligned site for comparing individual shores on the same seed.
    Integer cx = Integer.getInteger("descent.coastChunkX"),
        cz = Integer.getInteger("descent.coastChunkZ");
    if (cx != null || cz != null) {
      if (cx == null || cz == null || ((cx | cz) & 3) != 0)
        throw new IllegalArgumentException(
            "Both coast chunk coordinates must be multiples of four");
      return new ChunkPos(cx, cz);
    }
    var state = level.getChunkSource().randomState();
    var source = level.getChunkSource().getGenerator().getBiomeSource();
    // Use Minecraft alone to select the test site, independent of DH's approximations.
    var gen = level.getChunkSource().getGenerator();
    for (int z = -4096; z < 4096; z += 64)
      for (int x = -4096; x < 4096; x += 64) {
        if (Math.abs(x) + Math.abs(z) < 1024 || level.hasChunk(x >> 4, z >> 4)) continue;
        int seas = 0;
        for (int i = 0; i < 4; i++) {
          var biome =
              source.getNoiseBiome(
                  (x + (i & 1) * 60) >> 2, 15, (z + (i >> 1) * 60) >> 2, state.sampler());
          if (biome.is(BiomeTags.IS_OCEAN) && biome.value().getBaseTemperature() > .2f) seas++;
        }
        if (seas == 0 || seas == 4) continue;
        int low = 320, high = -2032;
        for (int i = 0; i < 4; i++) {
          int y =
              gen.getBaseHeight(
                  x + (i & 1) * 60,
                  z + (i >> 1) * 60,
                  Heightmap.Types.OCEAN_FLOOR_WG,
                  level,
                  state);
          low = Math.min(low, y);
          high = Math.max(high, y);
        }
        if (low <= 60 && high >= 65) return new ChunkPos(x >> 4, z >> 4);
      }
    throw new AssertionError("no unloaded coastline");
  }

  static boolean wet(FullDataSourceV2 data, int x, int z, int target) {
    var col = data.getColumnAtRelPos(x, z);
    if (col == null || col.isEmpty()) throw new AssertionError("empty coast column");
    for (long span : col) {
      int bottom = FullDataPointUtil.getBottomY(span);
      if (bottom <= target && target < bottom + FullDataPointUtil.getHeight(span))
        return data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(span)).isLiquid();
    }
    return false;
  }

  /** Seed zero, standard Hadal preset. Generate the distant version before Minecraft loads it. */
  static void trench(ServerLevel level, ServerLevelWrapper_neoforge world, IDhServerLevel dh) {
    var gen = new DhChunkGenerator_neoforge(dh);
    try {
      var results = new ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
      gen.queueGenEvent(
              -204,
              432,
              4,
              EDhApiDistantGeneratorMode.FEATURES,
              EDhApiWorldGenerationStep.LIGHT,
              ThreadPoolUtil.getWorldGenExecutor(),
              c -> results.add((ChunkWrapper_neoforge) c))
          .orTimeout(115, TimeUnit.SECONDS)
          .join();
      if (results.size() != 16 || level.hasChunk(-204, 432))
        throw new AssertionError("trench region was missing or loaded");
      var c =
          results.stream()
              .filter(w -> w.getChunk().getPos().equals(new ChunkPos(-204, 432)))
              .findFirst()
              .orElseThrow();
      var chunk = c.getChunk();
      System.out.println("RESULT trench wrappers " + c.getClass() + " " + chunk.getClass());
      if (c.getClass() != ChunkWrapper_neoforge.class || chunk.getClass() != ProtoChunk.class)
        throw new AssertionError("no native scratch wrapper");
      var lookups = new LodLookups(level.getMinBuildHeight(), level.getMaxBuildHeight());
      lookups.checkWater((ProtoChunk) chunk, c);
      int pure = 0;
      for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y += 16)
        if (lookups.waterAt(y) != null) pure++;
      if (pure < 100 || lookups.waterAt(-1728) != null || lookups.waterAt(63) != null)
        throw new AssertionError("unsafe water bounds " + pure);
      compare(world, c);
      var display = FullDataSourceV2.createFromChunk(world, c);
      try {
        OceanViewCheck.run(level, world, display);
      } finally {
        display.close();
      }
      var real = level.getChunk(-204, 432);
      int wet = 0;
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) {
          int bed = real.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
          if (bed >= -1650 || !c.getBlockState(x, bed, z).isSolid())
            throw new AssertionError("trench floor at " + x + "," + bed + "," + z);
          for (int h = bed + 1; h < level.getSeaLevel(); h++) {
            if (!c.getBlockState(x, h, z).isLiquid())
              throw new AssertionError("dry preview at " + x + "," + h + "," + z);
            wet++;
          }
        }
      System.out.println(
          "RESULT trench 256 beds, "
              + wet
              + " water positions, "
              + pure
              + " uniform sections, native block/biome/light spans matched");
    } finally {
      gen.close();
    }
  }

  static void coast(ServerLevel level, ServerLevelWrapper_neoforge world, IDhServerLevel dh) {
    var at = chooseCoast(level);
    System.out.println("RESULT coast candidate " + at);
    var gen = new DhChunkGenerator_neoforge(dh);
    var rough = new DhRoughSurfaceGenerator_neoforge(world, gen);
    int cx = at.x & ~7, cz = at.z & ~7;
    var data = FullDataSourceV2.createEmpty(DhSectionPos.encode((byte) 7, cx >> 3, cz >> 3));
    try {
      rough.generateSurface(
          cx, cz, 8, 8, (byte) 1, data, EDhApiDistantGeneratorMode.FEATURES, a -> {});
      var results = new ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
      gen.queueGenEvent(
              at.x,
              at.z,
              4,
              EDhApiDistantGeneratorMode.FEATURES,
              EDhApiWorldGenerationStep.LIGHT,
              ThreadPoolUtil.getWorldGenExecutor(),
              c -> results.add((ChunkWrapper_neoforge) c))
          .orTimeout(115, TimeUnit.SECONDS)
          .join();
      if (results.size() != 16 || level.hasChunk(at.x, at.z))
        throw new AssertionError("coast region was missing or loaded");
      int sea = level.getSeaLevel() - 1, target = sea - level.getMinBuildHeight();
      int water = 0, changed = 0, approximate = 0, coarseWet = 0, encoded = 0;
      var p = new BlockPos.MutableBlockPos();
      for (var result : results) {
        var pos = result.getChunk().getPos();
        var real = level.getChunk(pos.x, pos.z);
        var detail = FullDataSourceV2.createFromChunk(world, result);
        try {
          for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
              int wx = pos.getMinBlockX() + x, wz = pos.getMinBlockZ() + z;
              p.set(wx, sea, wz);
              boolean wet = real.getFluidState(p).is(FluidTags.WATER);
              if (wet) water++;
              if (wet != result.getChunk().getFluidState(p).is(FluidTags.WATER)) changed++;
              // Check source water separately. Waterlogged plants may be represented as vegetation.
              if (real.getBlockState(p).is(Blocks.WATER)
                  && result.getChunk().getBlockState(p).is(Blocks.WATER)) {
                if (!wet(detail, wx & 63, wz & 63, target))
                  throw new AssertionError("DH lost water at " + p);
                encoded++;
              }
              if (((x | z) & 1) == 0) {
                boolean far = wet(data, (wx - cx * 16) / 2, (wz - cz * 16) / 2, target);
                if (far) coarseWet++;
                if (far != wet) approximate++;
              }
            }
        } finally {
          detail.close();
        }
      }
      System.out.println("RESULT coast source water preserved " + encoded);
      System.out.println(
          "RESULT coast water="
              + water
              + "/4096 detailed differences="
              + changed
              + " rough water="
              + coarseWet
              + "/1024 rough differences="
              + approximate);
      if (water == 0
          || water == 4096
          || changed != 0
          || encoded == 0
          || coarseWet == 0
          || coarseWet == 1024
          || approximate > Integer.getInteger("descent.maxRoughCoastDifferences", 102))
        throw new AssertionError("coast mismatch");
    } finally {
      data.close();
      rough.close();
      gen.close();
    }
  }
}
