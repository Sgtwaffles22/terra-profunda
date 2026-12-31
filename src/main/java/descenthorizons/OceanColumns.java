package descenthorizons;

import com.seibel.distanthorizons.core.dataObjects.fullData.FullDataPointIdMap;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import descent.Depth;
import descent.OceanView;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Per-mesh render input. No changes to DH's shared columns, palette or generation status. */
public final class OceanColumns implements AutoCloseable {
  private static final ThreadLocal<OceanColumns> ACTIVE = new ThreadLocal<>();
  private static final int FULL = 1, LIMITED = 2;
  private final OceanColumns previous;
  private final boolean limited;
  private final int zero, surface;
  private LongArrayList scratch;
  private boolean affected;
  private MeshFilters filters;

  public static MeshFilters filters() {
    var mesh = ACTIVE.get();
    if (mesh == null) return null;
    if (mesh.filters == null) mesh.filters = new MeshFilters();
    return mesh.filters;
  }

  private OceanColumns(Level world) {
    previous = ACTIVE.get();
    limited = OceanView.limited(world);
    zero = -world.getMinBuildHeight();
    surface = zero + world.getSeaLevel();
    ACTIVE.set(this);
  }

  public static OceanColumns begin(IClientLevelWrapper wrapper) {
    if (wrapper == null || wrapper.getMinHeight() != Depth.BEYOND
        || !(wrapper.getWrappedMcObject() instanceof Level world)
        || world.dimension() != Level.OVERWORLD || !Depth.hadal(world)
        || world.getMinBuildHeight() != wrapper.getMinHeight() || world.getSeaLevel() <= 1)
      return null;
    return new OceanColumns(world);
  }

  @Override
  public void close() {
    if (previous == null) ACTIVE.remove();
    else ACTIVE.set(previous);
  }

  public static boolean active() {
    return ACTIVE.get() != null;
  }

  public int mode() {
    return !affected ? 0 : limited ? LIMITED : FULL;
  }

  public static boolean stale(int mode, IClientLevelWrapper wrapper) {
    return mode != 0 && (mode == LIMITED) != OceanView.limited(wrapper.getWrappedMcObject());
  }

  public static LongArrayList view(FullDataPointIdMap palette, LongArrayList column) {
    OceanColumns build = ACTIVE.get();
    if (build == null || column == null || column.size() < 2
        || (!build.limited && build.affected)) return column;
    try {
      return build.select(palette, column);
    } catch (IndexOutOfBoundsException badId) {
      // DH handles broken entries in its normal conversion path.
      return column;
    }
  }

  @SuppressWarnings("unchecked")
  private static boolean ocean(FullDataPointIdMap palette, int id) {
    var biome = palette.getBiomeWrapper(id);
    return biome != null && biome.getWrappedMcObject() instanceof Holder<?> holder
        && holder.value() instanceof Biome && ((Holder<Biome>) holder).is(BiomeTags.IS_OCEAN);
  }

  private LongArrayList select(FullDataPointIdMap palette, LongArrayList col) {
    // Spans descend from the sky. A solid first hit, river, lake, gap or interrupted
    // water column must keep its native view, even in a mostly ocean section.
    int expected = surface;
    boolean wet = false;
    int keep = 0;
    for (int i = 0; i < col.size(); ++i) {
      long point = col.getLong(i);
      int bottom = FullDataPointUtil.getBottomY(point);
      int top = bottom + FullDataPointUtil.getHeight(point);
      if (top <= bottom) return col;
      int id = FullDataPointUtil.getId(point);
      var block = palette.getBlockStateWrapper(id);
      if (block == null) return col;
      if (!wet && bottom >= surface && block.isAir()) continue;
      if (top != expected || !(block.getWrappedMcObject() instanceof BlockState state)
          || !state.is(Blocks.WATER) || !state.getFluidState().isSource()) return col;
      if (!wet && !ocean(palette, id)) return col;
      wet = true;
      if (top > zero + 1) keep = i + 1;
      expected = bottom;
      if (bottom >= zero) continue;

      // Require a real, opaque backing material. Keep one dark floor block at Y 0
      // under the translucent water, never a cutout into the sky. Do not search caves.
      for (int j = i + 1; j < col.size() && j <= i + 16; ++j) {
        long material = col.getLong(j);
        int low = FullDataPointUtil.getBottomY(material);
        if (low >= expected || low + FullDataPointUtil.getHeight(material) != expected) return col;
        expected = low;
        var bed = palette.getBlockStateWrapper(FullDataPointUtil.getId(material));
        if (bed == null || bed.isAir()) return col;
        if (bed.isSolid() && bed.isFullBlock() && !bed.isLiquid() && bed.getOpacity() >= 16
            && bed.getLightEmission() == 0) {
          affected = true;
          if (!limited) return col;
          // DH consumes each column synchronously before asking for the next one.
          if (scratch == null) scratch = new LongArrayList(Math.max(8, keep + 1));
          scratch.clear();
          scratch.addElements(0, col.elements(), 0, keep);
          long last = col.getLong(keep - 1);
          int high = FullDataPointUtil.getBottomY(last) + FullDataPointUtil.getHeight(last);
          scratch.set(keep - 1, FullDataPointUtil.setHeight(
              FullDataPointUtil.setBottomY(last, zero + 1), high - zero - 1));
          long floor = FullDataPointUtil.setHeight(FullDataPointUtil.setBottomY(material, zero), 1);
          scratch.add(FullDataPointUtil.setSkyLight(FullDataPointUtil.setBlockLight(floor, (byte) 0), 0));
          return scratch;
        }
        if (!(bed.getWrappedMcObject() instanceof BlockState submerged)
            || !submerged.getFluidState().isSourceOfType(net.minecraft.world.level.material.Fluids.WATER))
          return col;
      }
      return col;
    }
    return col;
  }
}
