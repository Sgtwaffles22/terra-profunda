package testmod;

import terra.Ascension;
import terra.Strata;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/** The narrow desert coast in a fresh Ascension Large Oceans world. */
public final class ShoreProbe {
  private ShoreProbe() {}

  public static void verify(ServerLevel level) {
    var src = level.getChunkSource();
    var gen = src.getGenerator();
    var state = src.randomState();
    var climate = state.sampler();
    var strata = (Strata) gen.getBiomeSource();
    // Reproduce the original Rolling world with its landforms enabled.
    var prior = new Ascension(new terra.MountainOptions(500, 100, 100, 300, true, true, terra.Landforms.DEFAULT), 10);
    if (level.getSeed() != -5760616096343410048L || strata.size() != 1
        || prior.surface(climate, -653, -733) != 286)
      throw new AssertionError("wrong reef fixture");
    int old = 0, now = 0, max = 0;
    for (int z = -976; z < -640; z++)
      for (int x = -912; x < -576; x++) {
        if (prior.surface(climate, x, z) > 110) old++;
        int h = strata.mountains.surface(climate, x, z);
        if (h > 110) now++;
        max = Math.max(max, h);
      }
    System.out.println("PROBE reef elevated profiles " + old + " -> " + now + " max=" + max);
    if (old < 1000 || now > 0) throw new AssertionError("false coastal uplift");
    var pos = new BlockPos.MutableBlockPos();
    int[] previous = new int[48];
    int worst = 0, highest = 0;
    for (int z = -752; z < -704; z++) {
      int last = 0;
      for (int x = -672; x < -624; x++) {
        var chunk = level.getChunk(x >> 4, z >> 4, ChunkStatus.CARVERS, true);
        int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x & 15, z & 15);
        if (z > -752) worst = Math.max(worst, Math.abs(y - previous[x + 672]));
        if (x > -672) worst = Math.max(worst, Math.abs(y - last));
        highest = Math.max(highest, y);
        previous[x + 672] = last = y;
        if (z == -733 && (x == -653 || x == -654)) {
          int top = gen.getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,level,state) - 1;
          if (y != 62 || top != y || !chunk.getBlockState(pos.set(x, 63, z)).isAir()
              || !chunk.getBlockState(pos.set(x, 286, z)).isAir())
            throw new AssertionError("remaining pillar " + x + " " + y + " predicted " + top);
        }
      }
    }
    System.out.println("PROBE 2304 coast columns max=" + highest + " worst step=" + worst);
    if (highest > 100 || worst > 12) throw new AssertionError("reef steps");
  }
}
