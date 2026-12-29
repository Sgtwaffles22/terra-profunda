package testfield;

import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhRoughSurfaceGenerator_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import descent.HadalOcean;
import descent.Strata;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Seed zero, standard Hadal. Compare real blocks, DH scratch blocks and encoded full data. */
final class MarineCheck {
  private record Column(ServerLevel level, ChunkWrapper_neoforge preview, FullDataSourceV2 data)
      implements AutoCloseable {
    @Override
    public void close() {
      data.close();
    }

    void at(BlockPos pos, Block expected) {
      var real = level.getBlockState(pos);
      var scratch = preview.getChunk().getBlockState(pos);
      // Vanilla seagrass may occupy a flooded cell once the full chunk is decorated.
      // Check bubble columns and solid features explicitly.
      for (var state : new net.minecraft.world.level.block.state.BlockState[] {real, scratch}) {
        boolean matches =
            expected == Blocks.WATER
                ? state.getFluidState().is(FluidTags.WATER)
                : state.is(expected);
        if (!matches)
          throw new AssertionError(
              pos + " expected " + expected + ", world " + real + ", preview " + scratch);
      }
      verifyEncoded(pos);
    }

    void islandBed(BlockPos pos) {
      var real = level.getBlockState(pos);
      var scratch = preview.getChunk().getBlockState(pos);
      // The playable ore pass may replace deepslate at a trench wall.
      // FeatureDecorationMixin deliberately skips this pass in DH scratch chunks.
      boolean ore = real.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) && scratch.is(Blocks.DEEPSLATE);
      if (!real.blocksMotion() || !scratch.blocksMotion() || (!scratch.is(real.getBlock()) && !ore))
        throw new AssertionError("islet floor " + pos + ", world " + real + ", preview " + scratch);
      verifyEncoded(pos);
    }

    private void verifyEncoded(BlockPos pos) {
      var scratch = preview.getChunk().getBlockState(pos);
      var col = data.getColumnAtRelPos(pos.getX() & 63, pos.getZ() & 63);
      int target = pos.getY() - level.getMinBuildHeight();
      if (col != null) {
        for (long span : col) {
          int bottom = FullDataPointUtil.getBottomY(span);
          if (target < bottom || target >= bottom + FullDataPointUtil.getHeight(span)) continue;
          var block = data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(span));
          if (!scratch.equals(block.getWrappedMcObject()))
            throw new AssertionError(pos + " expected encoded " + scratch + ", got " + block);
          return;
        }
      }
      throw new AssertionError("missing encoded span at " + pos);
    }
  }

  private static Column generate(
      ServerLevel level,
      ServerLevelWrapper_neoforge world,
      DhChunkGenerator_neoforge gen,
      BlockPos pos) {
    var at = new ChunkPos(pos);
    var results = tile(gen, at);
    if (level.hasChunk(at.x, at.z)) throw new AssertionError("preloaded site " + pos);
    var sample =
        results.stream().filter(w -> w.getChunk().getPos().equals(at)).findFirst().orElseThrow();
    OceanCheck.compare(world, sample);
    // Finish DH's own conversion before the corresponding Minecraft chunk is loaded.
    return new Column(level, sample, FullDataSourceV2.createFromChunk(world, sample));
  }

  private static ConcurrentLinkedQueue<ChunkWrapper_neoforge> tile(
      DhChunkGenerator_neoforge gen, ChunkPos at) {
    var results = new ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
    gen.queueGenEvent(
            at.x & ~3,
            at.z & ~3,
            4,
            EDhApiDistantGeneratorMode.FEATURES,
            EDhApiWorldGenerationStep.LIGHT,
            ThreadPoolUtil.getWorldGenExecutor(),
            c -> results.add((ChunkWrapper_neoforge) c))
        .orTimeout(115, TimeUnit.SECONDS)
        .join();
    if (results.size() != 16) throw new AssertionError("incomplete tile at " + at);
    return results;
  }

  // Every 128 blocks the centre of a submerged passage opens through the original
  // floor. Select a deep, temperate ocean with room below it for the entire passage.
  private static BlockPos passage(ServerLevel level, Strata source) {
    var climate = level.getChunkSource().randomState().sampler();
    var origin = new DensityFunction.SinglePointContext(0, 0, 0);
    long phase = Math.round(climate.humidity().compute(origin) * 1000000) & 255;
    for (int x = 1024; x < 8192; x += 128) {
      int lane = (int) Math.round(63 + 15 * Math.sin(x * .034 + phase));
      for (int z = lane - 4096; z < 4096; z += 128) {
        var biome = source.getNoiseBiome(x >> 2, 15, z >> 2, climate);
        if (!biome.is(BiomeTags.IS_OCEAN) || biome.value().getBaseTemperature() < .25f) continue;
        int y = HadalOcean.seabed(climate, x, z, source);
        if (y >= -300 || y <= source.seaFloor() + 54) continue;
        if (source.flatOceans) {
          if (y == HadalOcean.basinFloor(source)) return new BlockPos(x, y, z);
          continue;
        }
        // Verify the outside wall intersects the seabed lining in this chunk.
        // A detached passage can be removed by the real cave support pass.
        int direction = (z & 15) < 8 ? 1 : -1;
        boolean connected = true;
        for (int side = 1; side <= 8; side++) {
          int az = z + side * direction;
          int bed = HadalOcean.seabed(climate, x, az, source);
          if (bed <= source.seaFloor() + 54
              || bed < y - 12
              || bed >= y + 30
              || !source.getNoiseBiome(x >> 2, 15, az >> 2, climate).is(BiomeTags.IS_OCEAN)
              || (side == 8 && bed > y - 5)) {
            connected = false;
            break;
          }
        }
        if (connected) return new BlockPos(x, y, z);
      }
    }
    throw new AssertionError("no submerged passage fixture");
  }

  // Optional large-ocean replay on a fixed seed.
  private static void checkShelf(
      ServerLevel level, ServerLevelWrapper_neoforge world, DhChunkGenerator_neoforge gen) {
    var floor = new BlockPos(200, 30, 960);
    if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof Strata source)
        || !source.flatOceans
        || HadalOcean.basinFloor(source) != -1028
        || HadalOcean.seabed(level.getChunkSource().randomState().sampler(), 200, 960, source)
            != 40) throw new AssertionError("expected the large-ocean shelf fixture");
    try (var column = generate(level, world, gen, floor)) {
      var rock = level.getBlockState(floor);
      if (!rock.blocksMotion()) throw new AssertionError("missing shelf floor " + floor);
      column.at(floor, rock.getBlock());
      for (int y = 31; y <= 62; y++) column.at(floor.atY(y), Blocks.WATER);
      column.at(floor.atY(27), Blocks.WATER);
    }
    System.out.println("RESULT intact shelf water, bed and aquifer in real and encoded DH preview");

    checkIsland(level, world, gen, source, 54, 664, 66, 676);
    checkIsland(level, world, gen, source, -121, 240, -107, 257);
  }

  private static void checkIsland(
      ServerLevel level,
      ServerLevelWrapper_neoforge world,
      DhChunkGenerator_neoforge gen,
      Strata source,
      int x0, int z0, int x1, int z1) {
    // The trench island straddles two DH sections at Z 256. Check each two-block sample
    // touching the original footprint, including the western edge at negative X.
    var rough = new DhRoughSurfaceGenerator_neoforge(world, gen);
    int wet = 0;
    try {
      for (int sx = x0 >> 7; sx <= x1 >> 7; sx++)
        for (int sz = z0 >> 7; sz <= z1 >> 7; sz++)
          try (var data = FullDataSourceV2.createEmpty(DhSectionPos.encode((byte) 7, sx, sz))) {
            rough.generateSurface(
                sx << 3, sz << 3, 8, 8, (byte) 1, data, EDhApiDistantGeneratorMode.FEATURES, a -> {});
            for (int x = Math.max(x0 & ~1, sx << 7); x <= Math.min(x1, (sx << 7) + 127); x += 2)
              for (int z = Math.max(z0 & ~1, sz << 7); z <= Math.min(z1, (sz << 7) + 127); z += 2) {
                if (!OceanCheck.wet(data, (x & 127) >> 1, (z & 127) >> 1, 62 - level.getMinBuildHeight()))
                  throw new AssertionError("dry rough island at " + x + "," + z);
                wet++;
              }
          }
    } finally {
      rough.close();
    }
    int expected = ((x1 >> 1) - (x0 >> 1) + 1) * ((z1 >> 1) - (z0 >> 1) + 1);
    if (wet != expected) throw new AssertionError("rough coverage " + wet + "/" + expected);
    System.out.println("RESULT " + wet + " rough water samples over former island");

    // Finish the previews on both sides of the tile boundary before loading any real chunk.
    var samples = new ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
    for (int tx = x0 >> 6; tx <= x1 >> 6; tx++)
      for (int tz = z0 >> 6; tz <= z1 >> 6; tz++)
        samples.addAll(tile(gen, new ChunkPos(tx << 2, tz << 2)));
    for (int x = x0 >> 4; x <= x1 >> 4; x++)
      for (int z = z0 >> 4; z <= z1 >> 4; z++)
        if (level.hasChunk(x, z)) throw new AssertionError("preloaded island " + x + "," + z);
    var climate = level.getChunkSource().randomState().sampler();
    int checked = 0;
    for (var sample : samples) {
      var at = sample.getChunk().getPos();
      if (at.getMaxBlockX() < x0 || at.getMinBlockX() > x1
          || at.getMaxBlockZ() < z0 || at.getMinBlockZ() > z1) continue;
      OceanCheck.compare(world, sample);
      try (var column =
          new Column(level, sample, FullDataSourceV2.createFromChunk(world, sample))) {
        for (int x = Math.max(at.getMinBlockX(), x0); x <= Math.min(at.getMaxBlockX(), x1); x++)
          for (int z = Math.max(at.getMinBlockZ(), z0);
              z <= Math.min(at.getMaxBlockZ(), z1);
              z++) {
            int floor = HadalOcean.seabed(climate, x, z, source);
            if (floor > -1028) throw new AssertionError("shallow island fixture at " + x + "," + z);
            var bed = new BlockPos(x, floor, z);
            column.islandBed(bed);
            for (int y = floor + 1; y <= 62; y++) column.at(bed.atY(y), Blocks.WATER);
            if (!level.getBlockState(bed.atY(63)).isAir()
                || !sample.getChunk().getBlockState(bed.atY(63)).isAir())
              throw new AssertionError("dry island above " + bed);
            checked++;
          }
      }
    }
    if (checked != (x1 - x0 + 1) * (z1 - z0 + 1)) throw new AssertionError("island coverage " + checked);
    System.out.println("RESULT " + checked + " former island and neighboring columns matched encoded DH water");
  }

  static void check(ServerLevel level, ServerLevelWrapper_neoforge world, IDhServerLevel dh) {
    if (Boolean.getBoolean("descent.checkShelf")) {
      var gen = new DhChunkGenerator_neoforge(dh);
      try {
        checkShelf(level, world, gen);
      } finally {
        gen.close();
      }
      return;
    }
    if (level.getSeed() != 0
        || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof Strata source)
        || !source.hadal
        || !source.geo.enabled
        || source.size() != 0)
      throw new AssertionError("marine checks require seed zero and the standard Hadal preset");
    var gen = new DhChunkGenerator_neoforge(dh);
    try {
      if (source.flatOceans) {
        var floor = passage(level, source);
        try (var column = generate(level, world, gen, floor)) {
          column.at(floor.above(), Blocks.WATER);
          if (!level.getBlockState(floor).isSolid()) throw new AssertionError("floor " + floor);
          for (int i = 1; i <= 6; i++) column.at(floor.below(i), Blocks.DEEPSLATE);
          column.at(floor.below(11), Blocks.DEEPSLATE);
          for (int i = 16; i <= 30; i++) column.at(floor.below(i), Blocks.WATER);
          for (int i = 31; i <= 35; i++) column.at(floor.below(i), Blocks.DEEPSLATE);
        }
        System.out.println("RESULT sealed flat bed over flooded passage at " + floor);
        return;
      }
      // Formerly the support pass removed all 36 blocks at the passage mouth.
      var suspended = new BlockPos(1024, -452, -1606);
      try (var column = generate(level, world, gen, suspended)) {
        for (int depth = -1; depth <= 30; depth++) column.at(suspended.below(depth), Blocks.WATER);
        for (int depth = 31; depth <= 37; depth++)
          column.at(suspended.below(depth), Blocks.DEEPSLATE);
      }
      if (!level.getBlockState(suspended.below(38)).is(Blocks.SMOOTH_BASALT))
        throw new AssertionError("footing overwrote the original support");
      System.out.println("RESULT formerly unsupported passage now flooded over solid rock");
      var opening = passage(level, source);
      try (var column = generate(level, world, gen, opening)) {
        for (int depth = -1; depth <= 30; depth++) column.at(opening.below(depth), Blocks.WATER);
        column.at(opening.below(31), Blocks.DEEPSLATE);
      }
      System.out.println("RESULT flooded passage through original floor at " + opening);
      // Fixed fixtures shared with the terrain-only LandscapeProbe.
      var gallery = new BlockPos(-4417, -550, -2510);
      try (var column = generate(level, world, gen, gallery)) {
        column.at(gallery, Blocks.WATER);
        column.at(gallery.above(13), Blocks.TUFF);
      }
      var arch = new BlockPos(-2383, -761, -4314);
      try (var column = generate(level, world, gen, arch)) {
        column.at(arch, Blocks.TUFF);
        column.at(arch.below(8), Blocks.WATER);
      }
      var vent = new BlockPos(-3547, -1018, 495);
      try (var column = generate(level, world, gen, vent)) {
        column.at(vent, Blocks.BUBBLE_COLUMN);
        var magma = vent.below();
        while (magma.getY() > vent.getY() - 4
            && level.getBlockState(magma).is(Blocks.BUBBLE_COLUMN)) magma = magma.below();
        column.at(magma, Blocks.MAGMA_BLOCK);
        column.at(magma.below(), Blocks.BASALT);
      }
      System.out.println("RESULT chamber, arch, vent, native conversion and marine preview passed");
    } finally {
      gen.close();
    }
  }
}
