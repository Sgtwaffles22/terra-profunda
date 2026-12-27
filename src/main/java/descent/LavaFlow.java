package descent;

import descent.api.NetherRegion;
import net.minecraft.core.*;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.material.*;

/** Both vanilla and Lithium ask for the slope search radius without passing a position. */
public final class LavaFlow {
  private static final ThreadLocal<LevelReader> SEARCH = new ThreadLocal<>();

  public static boolean searching(LevelReader level) {
    return SEARCH.get() == level;
  }

  // Reuse the thread-local entry. Restoring null releases the world after each spread.
  public static LevelReader swapSearch(LevelReader active) {
    var previous = SEARCH.get();
    SEARCH.set(active);
    return previous;
  }

  public static int delay(LevelReader level, BlockPos pos, Fluid fluid, int original) {
    return (fluid == Fluids.LAVA || fluid == Fluids.FLOWING_LAVA)
            && NetherRegion.underground(level, pos)
        ? 10
        : original;
  }

  private LavaFlow() {}
}
