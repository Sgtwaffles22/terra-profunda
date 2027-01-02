import terra.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.*;

/**
 * Invoke check on the server thread of a fresh Large Oceans world, seed 8327111898828278124. Visit
 * the eastern chunks first. Check both the native land mask and the decorated blocks. The ice
 * fingerprint covers packed and blue ice throughout the surrounding 64 by 64 area.
 */
public final class FrozenIslandTest {
  public static void check(ServerLevel l) {
    var gen = (NoiseBasedChunkGenerator) l.getChunkSource().getGenerator();
    var src = (Strata) gen.getBiomeSource();
    // The original fixture predates the current shelf profile. Retain its
    // expectations when checking the historic generator.
    boolean recent = src.ascension && src.options.generation() >= 13;
    var random = l.getChunkSource().randomState();
    var slice = LevelHeightAccessor.create(48, 32);
    var pos = new BlockPos.MutableBlockPos();
    for (var stage : new ChunkStatus[] {ChunkStatus.CARVERS, ChunkStatus.FULL}) {
      int nativeLand = 0,
          removed = 0,
          dry = 0,
          protectedIce = 0,
          ice = 0,
          icebergs = 0,
          upper = 0,
          gaps = 0,
          badFloor = 0;
      long hash = 0;
      for (int x = 3711; x >= 3648; x--)
        for (int z = 4192; z <= 4255; z++) {
          var c = l.getChunk(x >> 4, z >> 4, stage);
          int h = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, slice, random) - 1;
          int bed = HadalOcean.seabed(random.sampler(), x, z, src);
          for (int y = 0; y <= 115; y++) {
            var s = c.getBlockState(pos.set(x, y, z));
            if (s.is(BlockTags.ICE)) {
              ice++;
              if (s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE)) {
                icebergs++;
                hash = hash * 31 + (x * 128L + y) * 8192 + z + (s.is(Blocks.BLUE_ICE) ? 1 : 0);
                if (h >= 62) protectedIce++;
              }
            }
          }
          if (h < 62 || x < 3664 || x > 3702 || z < 4200 || z > 4234) continue;
          nativeLand++;
          if (OceanIslet.remove(gen, random, src, x, z, h, bed)) removed++;
          if (bed >= 0) upper++;
          var surface = c.getBlockState(pos.set(x, 62, z));
          if (!surface.getFluidState().is(FluidTags.WATER) && !surface.is(BlockTags.ICE)) dry++;
          for (int y = 63; y <= 80; y++) {
            var s = c.getBlockState(pos.setY(y));
            if (!(s.isAir() || s.is(BlockTags.ICE) || s.is(Blocks.SNOW))) dry++;
          }
          for (int y = bed + 1; y < 62; y++) {
            var s = c.getBlockState(pos.setY(y));
            if (!s.getFluidState().is(FluidTags.WATER) && !s.is(BlockTags.ICE)) gaps++;
          }
          if (!c.getBlockState(pos.setY(bed)).blocksMotion()) badFloor++;
        }
      System.out.println(
          "PROBE frozen "
              + stage
              + " land="
              + nativeLand
              + " eligible="
              + removed
              + " aboveZero="
              + upper
              + " dry="
              + dry
              + " ice="
              + ice
              + " iceberg="
              + icebergs
              + " hash="
              + hash
              + " capIce="
              + protectedIce
              + " gaps="
              + gaps
              + " missingBed="
              + badFloor);
      if (nativeLand != 690
          || upper != (recent ? 41 : 58)
          || removed != 690
          || dry != 0
          || protectedIce != 4
          || gaps != 0
          || badFloor != 0) throw new AssertionError("frozen island at " + stage);
      if (stage == ChunkStatus.FULL && (icebergs != (recent ? 4742 : 4682)
          || hash != (recent ? 5753253530299444113L : -7157895262226385314L)))
        throw new AssertionError("changed iceberg shape or material");
    }
  }
}
