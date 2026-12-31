package descenthorizons;

import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.core.level.IDhLevel;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhChunkPos;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import descent.Depth;
import java.util.ArrayList;
import net.minecraft.world.level.Level;

/** Only the center chunk survives the queue's block-light bake. DH copies every neighbor. */
public final class LightReach {
  private static final ThreadLocal<DhChunkPos> TARGET = new ThreadLocal<>();

  private LightReach() {}

  public static void bake(
      IDhLevel dh, IChunkWrapper center, ArrayList<IChunkWrapper> area, Runnable bake) {
    if (area.size() <= 1
        || !(dh instanceof IDhServerLevel local)
        || local.getServerLevelWrapper() == null
        || !(local.getServerLevelWrapper().getWrappedMcObject() instanceof Level level)
        || !Level.OVERWORLD.equals(level.dimension())
        || !Depth.matches(level)
        || center.getClass() != ChunkWrapper_neoforge.class) {
      bake.run();
      return;
    }
    for (var c : area) {
      if (c == null || c.getClass() != ChunkWrapper_neoforge.class) {
        bake.run();
        return;
      }
    }
    var previous = TARGET.get();
    TARGET.set(center.getChunkPos());
    try {
      bake.run();
    } finally {
      if (previous == null) TARGET.remove();
      else TARGET.set(previous);
    }
  }

  public static boolean reaches(int x, int z, int light) {
    var center = TARGET.get();
    if (center == null) return true;
    // A neighbor receiving zero light cannot contribute to the retained center.
    if (light < 1) return false;
    // DH subtracts max(1, opacity) per face step. Nothing at or beyond this
    // horizontal distance can contribute even one unit to the saved chunk.
    int dx = x - center.getMinBlockX();
    int dz = z - center.getMinBlockZ();
    return Math.max(0, Math.max(-dx, dx - 15)) + Math.max(0, Math.max(-dz, dz - 15)) < light;
  }
}
