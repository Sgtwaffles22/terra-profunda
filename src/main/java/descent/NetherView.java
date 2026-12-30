package descent;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/** Render thread only. Keep the camera flags independent of the dimension lightmap. */
public final class NetherView {
  private static boolean active, cavern;

  public static void update(BlockGetter access, BlockPos camera) {
    cavern = false;
    active = access instanceof Level level && NetherRegion.underground(level, camera);
  }

  public static void reset() {
    active = cavern = false;
  }

  // A cave can hide the sky without changing the compass, clock or music.
  public static void setCavern(boolean value) {
    cavern = value;
  }

  public static boolean cavern() {
    return cavern;
  }

  public static boolean active() {
    return active;
  }

  /** @deprecated For binary compatibility. Use the actual level's dimension type directly. */
  @Deprecated
  public static DimensionType light(DimensionType original) {
    return original;
  }

  private NetherView() {}
}
