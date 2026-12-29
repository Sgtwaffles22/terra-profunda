package testfield;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.chunkFileHandling.ChunkCompoundTagParser_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.roughSurface.height.DhRoughSurfaceHeightFinder_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import descenthorizons.Heights;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Run only on a disposable local DH 3.5.0 server. All disk fixtures stay in memory. */
@Mod("fieldcheck")
public final class Measure {
  public Measure() {
    NeoForge.EVENT_BUS.addListener(this::measure);
  }

  private static void require(boolean ok, String reason) {
    if (!ok) throw new AssertionError(reason);
  }

  private void measure(ServerStartedEvent event) {
    ServerLevel level = event.getServer().overworld();
    if (Boolean.getBoolean("descent.checkSpeed")) {
      Speed.run(level);
      System.out.println("FIELD done");
      return;
    }
    var world = ServerLevelWrapper_neoforge.getWrapper(level);
    var dh = (IDhServerLevel) world.getDhLevel();
    int min = level.getMinBuildHeight();
    require(min < -32 && world.getMinHeight() == min, "dimension minimum");
    var chunk = level.getChunk(0, 0);
    var pos = chunk.getPos();
    var control = ChunkSerializer.write(level, chunk);
    var loaded = ChunkCompoundTagParser_neoforge.createFromTag(level, dh, pos, control.copy());
    require(loaded != null, "complete chunk rejected");
    if (Boolean.getBoolean("descent.checkRefresh")) {
      if (min < -64) StartupCheck.run(dh);
      RefreshCheck.run(dh, min < -64);
      if (min < -64) OrderQueueCheck.run(dh);
    }
    if (Boolean.getBoolean("descent.checkQueue")) UpdateQueueCheck.run(dh, loaded);
    if (Boolean.getBoolean("descent.checkQueue")) LightQueueCheck.run(level, world, dh);
    var source = new ChunkWrapper_neoforge(chunk, world);
    source.createDhHeightMaps();
    require(
        loaded.getInclusiveMinBuildHeight() == min
            && loaded.getMinNonEmptyHeight() == min
            && loaded.copy().getMinNonEmptyHeight() == min,
        "wrapper lost the native dimension floor");
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        require(
            loaded.getSolidHeightMapValue(x, z) == source.getSolidHeightMapValue(x, z),
            "solid height did not survive disk round trip");
        require(
            loaded.getLightBlockingHeightMapValue(x, z)
                == source.getLightBlockingHeightMapValue(x, z),
            "opacity height did not survive disk round trip");
      }
    System.out.println("SURFACE native floor " + min + ", 256 real heightmap columns passed");

    // DH must signal a retry for an all-air protochunk. Even a valid section palette
    // alone does not prove that noise generation has completed.
    for (String status : List.of("structure_starts", "structure_references", "biomes")) {
      var tag = fixture(control, status, "air");
      require(
          ChunkCompoundTagParser_neoforge.createFromTag(level, dh, pos, tag) == null,
          "accepted unfinished disk chunk " + status);
    }
    System.out.println("RESULT empty partial chunks returned DH fallback");

    // Same section envelope as the air example. Negative surfaces are real terrain.
    var negative = parse(level, dh, pos, fixture(control, "full", "glowstone"));
    require(
        negative.getMinNonEmptyHeight() == -32 && negative.getMaxNonEmptyHeight() < 0,
        "negative-only column bounds");
    require(
        negative.getSolidHeightMapValue(8, 8) == -17
            && negative.getLightBlockingHeightMapValue(8, 8) == -17
            && negative.getNonAirHeightMapValue(8, 8) == -17,
        "negative heightmaps");
    require(
        negative.getWorldBlockLightPosList().stream().anyMatch(p -> p.getY() == -17),
        "subzero light source skipped");
    light(negative);
    // DH clears its temporary emitter values before propagating to transparent neighbours.
    require(negative.getDhBlockLight(8, -16, 8) == 14, "subzero light did not reach adjacent air");
    var negativeData = FullDataSourceV2.createFromChunk(world, negative);
    checkColumns(negativeData, min, false);

    var ocean = parse(level, dh, pos, fixture(control, "full", "stone", "water", "water"));
    require(
        ocean.getBlockState(8, -1, 8).isLiquid() && ocean.getBlockState(8, 0, 8).isLiquid(),
        "water cut at zero");
    light(ocean);
    checkColumns(FullDataSourceV2.createFromChunk(world, ocean), min, true);
    System.out.println("RESULT negative land, lighting and water crossing Y 0 passed");
    OceanCheck.compare(world, ocean);
    OceanCheck.compare(world, negative);
    OceanCheck.verifyWater(ocean);
    rough(level);
    if (Boolean.getBoolean("descent.checkFlat")) FlatCheck.check(level, world, dh);
    if (Boolean.getBoolean("descent.checkMarine")) MarineCheck.check(level, world, dh);
    if (Boolean.getBoolean("descent.checkTrench")) OceanCheck.trench(level, world, dh);
    if (Boolean.getBoolean("descent.checkCoast")) OceanCheck.coast(level, world, dh);
    System.out.println("FIELD done");
  }

  // Copy only coordinates and the disk version from the disposable control.
  // Each constant section has a one-element palette and needs no packed indices.
  private static CompoundTag fixture(CompoundTag control, String status, String... blocks) {
    var tag = new CompoundTag();
    for (String field : List.of("xPos", "yPos", "zPos", "DataVersion"))
      tag.putInt(field, control.getInt(field));
    tag.putString("Status", "minecraft:" + status);
    var sections = new ListTag();
    for (int i = 0; i < blocks.length; i++) {
      var block = new CompoundTag();
      block.putString("Name", "minecraft:" + blocks[i]);
      var palette = new ListTag();
      palette.add(block);
      var states = new CompoundTag();
      states.put("palette", palette);
      var section = new CompoundTag();
      section.putByte("Y", (byte) (i - 2));
      section.put("block_states", states);
      sections.add(section);
    }
    tag.put("sections", sections);
    return tag;
  }

  private static ChunkWrapper_neoforge parse(
      ServerLevel level, IDhServerLevel dh, ChunkPos pos, CompoundTag tag) {
    var result = ChunkCompoundTagParser_neoforge.createFromTag(level, dh, pos, tag);
    require(result != null, "valid synthetic terrain rejected");
    return result;
  }

  private static void light(ChunkWrapper_neoforge chunk) {
    DhLightingEngine.INSTANCE.lightChunk(chunk, new ArrayList<>(List.of(chunk)), 15);
  }

  private static void checkColumns(FullDataSourceV2 data, int min, boolean water) {
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        var spans = data.getColumnAtRelPos(x, z);
        require(spans != null && !spans.isEmpty(), "missing full data column");
        boolean bed = false, wet = false;
        for (long p : spans) {
          int bottom = min + FullDataPointUtil.getBottomY(p);
          int top = bottom + FullDataPointUtil.getHeight(p);
          var block = data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(p));
          if (bottom <= -17 && top > -17 && block.isSolid()) bed = true;
          if (bottom < 0 && top >= 0 && block.isLiquid()) wet = true;
        }
        require(bed && wet == water, "incorrect subzero spans at " + x + "," + z);
      }
  }

  private static void rough(ServerLevel level) {
    int min = level.getMinBuildHeight(), max = level.getMaxBuildHeight();
    var state = level.getChunkSource().randomState();
    var finder = new DhRoughSurfaceHeightFinder_neoforge(level, state, min, max);
    try {
      var bound = finder.getClass().getDeclaredField("minHeightInclusive");
      bound.setAccessible(true);
      require(bound.getInt(finder) == min, "rough scan minimum changed");
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
    System.out.println("RESULT caveless " + finder.usingCavelessDensity);
    var cache =
        level.getChunkSource().getGenerator().getBiomeSource() instanceof descent.Strata
            ? Heights.shared(level, state, min, max, finder.usingCavelessDensity)
            : null;
    finder.createThreadLocal();
    try {
      for (int x = -128; x < 128; x += 8)
        for (int z = -128; z < 128; z += 8) {
          int y = finder.findYAboveSurface(x, z);
          require(
              y >= min && y <= max && finder.findYAboveSurface(x, z) == y, "unstable rough height");
          if (cache != null) require(cache.get(x, z) == y, "rough cache missed a native height");
        }
    } finally {
      finder.removeThreadLocal();
    }
    System.out.println(
        "RESULT 1024 repeated rough heights, native minimum " + min + ", cache " + (cache != null));
  }
}
