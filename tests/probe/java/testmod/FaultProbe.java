package testmod;

import descent.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Check the result of the surface step before later features, ores and trees change it. */
final class FaultProbe {
  static void check(ServerLevel l) {
    Probe.require(l.getSeed() == 42, "unexpected seed");
    int samples = 0, matched = 0, columns = 0;
    for (int r = 0; r <= 130; r++)
      for (int i = -r; i <= r; i++)
        for (int j = -r; j <= r; j++) {
          if (Math.max(Math.abs(i), Math.abs(j)) != r) continue;
          int wx = i * 16 + 8, wz = j * 16 + 8;
          if (Relief.fault(l.getSeed(), wx, wz, Geology.DEFAULT) < .93) continue;
          var climate = l.getChunkSource().randomState().sampler();
          if (climate
                  .continentalness()
                  .compute(
                      new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(
                          wx, 64, wz))
              < .05) continue;
          var c = l.getChunk(i, j, ChunkStatus.SURFACE, true);
          for (int x = i * 16; x < i * 16 + 16; x++)
            for (int z = j * 16; z < j * 16 + 16; z++) {
              if (Relief.fault(l.getSeed(), x, z, Geology.DEFAULT) < .9) continue;
              var gen = l.getChunkSource().getGenerator();
              int y = c.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, x & 15, z & 15);
              int vanilla = gen.getBaseHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG,
                  l, l.getChunkSource().randomState()) - 1;
              if (vanilla < 64) continue;
              columns++;
              if (Math.abs(y-vanilla)<=1) matched++;
              if (columns >= 192) break;
            }
          if (++samples >= 24 || columns >= 192) {
            System.out.println("PROBE seed 42 natural land above faults " + matched + "/" + columns);
            Probe.require(columns>=48 && matched*100 >= columns*95, "fault modified land");
            return;
          }
        }
    throw new AssertionError("no fault candidates");
  }
}
