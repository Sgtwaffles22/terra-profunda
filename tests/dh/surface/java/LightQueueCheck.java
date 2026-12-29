package testfield;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.core.generation.DhLightingEngine;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import descent.Depth;
import descenthorizons.LightReach;
import java.util.ArrayList;
import net.minecraft.server.level.ServerLevel;

/** Compare all center light values, including caves, against the same unfiltered DH bake. */
final class LightQueueCheck {
  static void run(ServerLevel level, ServerLevelWrapper_neoforge world, IDhServerLevel dh) {
    var reference = new ArrayList<IChunkWrapper>();
    var sample = new ArrayList<IChunkWrapper>();
    for (int x = -2; x <= 0; x++) {
      for (int z = -2; z <= 0; z++) {
        var chunk = new ChunkWrapper_neoforge(level.getChunk(x, z), world);
        reference.add(chunk);
        sample.add(chunk.copy());
      }
    }
    var center = sample.get(4);
    long t = System.nanoTime();
    DhLightingEngine.INSTANCE.bakeChunkBlockLighting(reference.get(4), reference, 15);
    long mid = System.nanoTime();
    LightReach.bake(
        dh,
        center,
        sample,
        () -> {
          if (Depth.matches(level)) {
            // Negative chunk [-16,-1] x [-16,-1]. Traverse exactly fourteen faces diagonally.
            if (!LightReach.reaches(6, 6, 15) || LightReach.reaches(6, 7, 15))
              throw new AssertionError("wrong diagonal reach");
          }
          DhLightingEngine.INSTANCE.bakeChunkBlockLighting(center, sample, 15);
        });
    long end = System.nanoTime();
    if (!LightReach.reaches(6, 7, 15)) throw new AssertionError("leaked queue scope");
    int lit = 0, skipped = 0;
    for (int i = 0; i < sample.size(); ++i) {
      IChunkWrapper before = reference.get(i), after = sample.get(i);
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++)
          for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
            int expected = before.getDhBlockLight(x, y, z);
            if (expected != after.getDhBlockLight(x, y, z)) {
              if (i == 4 || !Depth.matches(level))
                throw new AssertionError("light mismatch " + i + " at " + x + "/" + y + "/" + z);
              ++skipped;
            }
            if (i == 4 && expected > 0) ++lit;
          }
    }
    if (Depth.matches(level) && (lit == 0 || skipped == 0))
      throw new AssertionError("fixture did not exercise both center and neighbor light");
    System.out.printf(
        "RESULT equal center lights=%d omitted scratch lights=%d native_us=%d filtered_us=%d%n",
        lit, skipped, (mid - t) / 1000, (end - mid) / 1000);
  }
}
