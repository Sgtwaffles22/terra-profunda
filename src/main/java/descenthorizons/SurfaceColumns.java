package descenthorizons;

import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import descent.Depth;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.world.level.Level;

/** DH scan bounds for Long Descent Overworlds. The world and storage origin never move. */
public final class SurfaceColumns {
  private SurfaceColumns() {}

  public interface Scan {
    boolean descentHorizons$bounded();
  }

  public static boolean enabled(Level level) {
    return level != null && Level.OVERWORLD.equals(level.dimension())
        && Depth.supported(level.getMinBuildHeight()) && Depth.matches(level);
  }

  public static boolean enabled(ILevelWrapper wrapper) {
    return wrapper != null && Depth.supported(wrapper.getMinHeight())
        && wrapper.getWrappedMcObject() instanceof Level level && enabled(level);
  }

  // DH stores descending half-open spans relative to the dimension minimum.
  // Clip old cache entries for display without changing their shared backing data.
  public static LongArrayList view(LongArrayList column, int min) {
    if (column == null || column.isEmpty() || min >= 0) return column;
    int floor = -min;
    if (FullDataPointUtil.getBottomY(column.getLong(column.size() - 1)) >= floor)
      return column;
    for (int i = 0; i < column.size(); i++) {
      long p = column.getLong(i);
      int bottom = FullDataPointUtil.getBottomY(p);
      if (bottom >= floor) continue;
      int height = bottom + FullDataPointUtil.getHeight(p) - floor;
      if (height <= 0) return new LongArrayList(column.elements(), 0, i);
      var copy = new LongArrayList(column.elements(), 0, i + 1);
      copy.set(i, FullDataPointUtil.setHeight(FullDataPointUtil.setBottomY(p, floor), height));
      return copy;
    }
    return column;
  }
}
