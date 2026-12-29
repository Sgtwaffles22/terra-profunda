package descenthorizons.mixin;

import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import descenthorizons.RefreshBatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Read only the coverage of the last successful upload, never the one still being built. */
@Mixin(value = LodRenderSection.class, remap = false)
abstract class MeshPriorityMixin implements RefreshBatch.Coverage {
  @Shadow private volatile int[] terrainColumnCounts;

  @Override
  public boolean descentHorizons$covered() {
    // DH 3.5 records one hit per occupied 2-by-2 cell in a 64-by-64 render section.
    int[] counts = terrainColumnCounts;
    return counts != null && counts.length > 4 && counts[4] == 32 * 32;
  }
}
