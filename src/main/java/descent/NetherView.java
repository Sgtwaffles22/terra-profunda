package descent;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/** Render thread only. Retain dimension settings, never a level or player. */
public final class NetherView {
  private static DimensionType source, nether;
  private static boolean cavern;

  public static void update(BlockGetter access, BlockPos camera) {
    cavern = false;
    if (access instanceof Level level && NetherRegion.underground(level, camera)) {
      if (source != level.dimensionType()) {
        source = level.dimensionType();
        nether = NetherRegion.mechanicsAt(level, camera);
      }
    } else reset();
  }

  public static void reset() {
    source = nether = null;
    cavern = false;
  }

  // The sky pass reads this after fog color is computed. A cave must never switch
  // on the Nether light map, compass, clock or music.
  public static void setCavern(boolean value) {
    cavern = value;
  }

  public static boolean cavern() {
    return cavern;
  }

  public static boolean active() {
    return nether != null;
  }

  public static DimensionType light(DimensionType original) {
    return original == source && nether != null ? nether : original;
  }

  private NetherView() {}
}
