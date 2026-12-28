package descent.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Locations exposed to /descent locate by an installed structure provider. */
public interface Landmark {
  default BlockPos anchor(BoundingBox box) {
    return box.getCenter();
  }

  default boolean carve() {
    return false;
  }

  default int district() {
    return -1;
  }
}
