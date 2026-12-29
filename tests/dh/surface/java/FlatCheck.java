package testfield;

import com.mojang.serialization.JsonOps;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.DhChunkGenerator_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.util.threading.ThreadPoolUtil;
import descent.HadalOcean;
import descent.Strata;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Search by climate only. A hole or pillar in either generated version must fail the test. */
final class FlatCheck {
  static void check(ServerLevel level, ServerLevelWrapper_neoforge world, IDhServerLevel dh) {
    if (level.getSeed() != 0
        || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof Strata source)
        || !source.hadal
        || !source.flatOceans)
      throw new AssertionError("expected fresh Hadal seed 0");
    int basin = HadalOcean.basinFloor(source), trench = source.seaFloor();
    if (!(trench < basin && basin < 0)) throw new AssertionError("ocean floor order");

    var climate = level.getChunkSource().randomState().sampler();
    var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
    var settings = BiomeSource.CODEC.encodeStart(ops, source).getOrThrow().getAsJsonObject();
    settings.getAsJsonObject("terrain").addProperty("ocean_depth", 0);
    var vanilla = (Strata) BiomeSource.CODEC.parse(ops, settings).getOrThrow();
    var basins = new ArrayList<BlockPos>();
    var trenches = new ArrayList<BlockPos>();
    int checks = 0, flat = 0, deep = 0;
    // Stay inside a DH 4x4 tile while crossing both Minecraft chunk boundaries.
    for (int z = -8192 + 16; z < 8192; z += 64)
      for (int x = -8192 + 16; x < 8192; x += 64) {
        int y = HadalOcean.seabed(climate, x, z, source);
        checks++;
        if (y < trench || y > 63 || HadalOcean.seabed(climate, x, z, vanilla) != 63)
          throw new AssertionError("ocean bounds or vanilla control at " + x + "," + z);
        if (y != basin && y != trench) continue;
        if (y == basin) flat++;
        else deep++;
        var sites = y == basin ? basins : trenches;
        // A trench may be only a few chunks wide or already occupied by a ruin.
        // Search internal seams in its DH tile before trying another tile.
        boolean found = false;
        for (int dz = 0; dz <= 32 && !found && sites.size() < 16; dz += 16)
          for (int dx = 0; dx <= 32; dx += 16)
            if (clear(climate, source, x + dx, z + dz, y)) {
              sites.add(new BlockPos(x + dx, y, z + dz));
              found = true;
              break;
            }
      }
    System.out.println("RESULT flat survey " + checks + " vanilla controls, basin " + flat
        + " trench " + deep + " candidate seams " + basins.size() + "/" + trenches.size());
    if (flat < 32 || deep < 2) throw new AssertionError("flat floors missing from climate survey");
    var generator = new DhChunkGenerator_neoforge(dh);
    try {
      verify("basin", basins, level, world, generator);
      verify("trench", trenches, level, world, generator);
    } finally {
      generator.close();
    }
  }

  private static boolean clear(Climate.Sampler climate, Strata source, int x, int z, int y) {
    for (int u = x - 8; u <= x + 8; u += 4)
      for (int v = z - 8; v <= z + 8; v += 4) {
        var biome = source.getNoiseBiome(u >> 2, 15, v >> 2, climate);
        if (!biome.is(BiomeTags.IS_OCEAN) || biome.value().getBaseTemperature() < .25f
            || HadalOcean.seabed(climate, u, v, source) != y) return false;
      }
    return true;
  }

  private static void verify(String kind, List<BlockPos> sites, ServerLevel level,
      ServerLevelWrapper_neoforge world, DhChunkGenerator_neoforge generator) {
    for (var center : sites) {
      int x = center.getX(), z = center.getZ(), bed = center.getY();
      int cx = x >> 4, cz = z >> 4, sea = level.getSeaLevel();
      if (level.hasChunk(cx, cz)) continue;
      var results = new ConcurrentLinkedQueue<ChunkWrapper_neoforge>();
      generator.queueGenEvent(cx & ~3, cz & ~3, 4, EDhApiDistantGeneratorMode.FEATURES,
              EDhApiWorldGenerationStep.LIGHT, ThreadPoolUtil.getWorldGenExecutor(),
              c -> results.add((ChunkWrapper_neoforge) c))
          .orTimeout(115, TimeUnit.SECONDS).join();
      if (results.size() != 16) throw new AssertionError("incomplete preview " + center);
      var tiles = new HashMap<ChunkPos, ChunkWrapper_neoforge>();
      for (var wrapper : results) {
        var cp = wrapper.getChunk().getPos();
        if (cp.x >= cx - 1 && cp.x <= cx && cp.z >= cz - 1 && cp.z <= cz) {
          if (level.hasChunk(cp.x, cp.z)) throw new AssertionError("preloaded chunk " + cp);
          tiles.put(cp, wrapper);
        }
      }
      if (tiles.size() != 4) throw new AssertionError("missing seam chunks " + center);
      // Structures intentionally replace the sediment. Exclude by bounding box, never by blocks.
      boolean occupied = false;
      for (var cp : tiles.keySet()) {
        level.getChunk(cp.x, cp.z);
        for (var start : level.structureManager().startsForStructure(cp, s -> true)) {
          var box = start.getBoundingBox();
          if (box.maxY() >= bed && box.minY() < sea
              && box.intersects(x - 8, z - 8, x + 7, z + 7)) occupied = true;
        }
      }
      if (occupied) {
        System.out.println("RESULT excluded structure at " + center);
        continue;
      }
      var pos = new BlockPos.MutableBlockPos();
      for (var cp : tiles.keySet()) {
        var real = level.getChunk(cp.x, cp.z);
        var preview = tiles.get(cp);
        var scratch = preview.getChunk();
        var data = FullDataSourceV2.createFromChunk(world, preview);
        try {
          int x0 = cp.x == cx ? x : x - 8, z0 = cp.z == cz ? z : z - 8;
          for (int u = x0; u < x0 + 8; u++)
            for (int v = z0; v < z0 + 8; v++) {
              pos.set(u, bed, v);
              var solid = real.getBlockState(pos);
              if (!solid.isSolid() || !solid.equals(scratch.getBlockState(pos))
                  || real.getHeight(Heightmap.Types.OCEAN_FLOOR, u & 15, v & 15) != bed)
                throw new AssertionError("bed mismatch " + pos + " real " + solid
                    + " preview " + scratch.getBlockState(pos));
              for (int h = bed + 1; h < sea; h++) {
                pos.setY(h);
                if (!real.getFluidState(pos).is(FluidTags.WATER)
                    || !scratch.getFluidState(pos).is(FluidTags.WATER))
                  throw new AssertionError("dry gap or pillar " + pos + " real "
                      + real.getBlockState(pos) + " preview " + scratch.getBlockState(pos));
              }
              var spans = data.getColumnAtRelPos(u & 63, v & 63);
              int covered = 0;
              if (spans != null)
                for (long packed : spans) {
                  int lo = level.getMinBuildHeight() + FullDataPointUtil.getBottomY(packed);
                  int hi = lo + FullDataPointUtil.getHeight(packed);
                  if (hi <= bed || lo >= sea) continue;
                  var state = (BlockState) data.mapping
                      .getBlockStateWrapper(FullDataPointUtil.getId(packed)).getWrappedMcObject();
                  if (lo <= bed ? !state.equals(solid) || hi != bed + 1
                      : !state.getFluidState().is(FluidTags.WATER))
                    throw new AssertionError("encoded span mismatch " + u + "," + lo + "," + v);
                  covered += Math.min(hi, sea) - Math.max(lo, bed);
                }
              if (covered != sea - bed) throw new AssertionError("incomplete spans " + pos);
            }
        } finally {
          data.close();
        }
      }
      System.out.println("RESULT flat " + kind + " " + center + " 256 beds, "
          + (256 * (sea - bed - 1)) + " water cells across four chunks matched DH");
      return;
    }
    throw new AssertionError("no structure-free " + kind + " seam");
  }
}
