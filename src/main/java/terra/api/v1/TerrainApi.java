package terra.api.v1;

import terra.internal.terracore.OceanFloor;
import java.util.OptionalInt;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import terra.Depth;
import terra.DistantWork;
import terra.HadalOcean;
import terra.Strata;

/**
 * Terra Core v1, supplied by Terra Profunda. Read-only queries for world generation.
 * Use block coordinates and the source and sampler from the same generation task.
 * No world lookup, chunk requests or global world state.
 */
public final class TerrainApi {
  private TerrainApi() {}

  /** True for all Terra Profunda biome sources, including classic presets. */
  public static boolean isTerra(BiomeSource source) {
    return source instanceof Strata;
  }

  /** True for the deep ocean profile, including Ascension. */
  public static boolean isHadal(BiomeSource source) {
    return source instanceof Strata terrain && terrain.hadal;
  }

  /** Inclusive upper Y of the integrated Nether. Empty for a separate Nether or other generators. */
  public static OptionalInt integratedNetherTop(BiomeSource source) {
    return source instanceof Strata terrain && terrain.integrated
        ? OptionalInt.of(terrain.top()) : OptionalInt.empty();
  }

  /** True only for Terra Profunda's temporary preview regions. Never place structures there. */
  public static boolean isPreview(WorldGenRegion region) {
    return region instanceof DistantWork.Region;
  }

  /** Whether the Hadal carving prediction applies to this structure generation context. */
  public static boolean hasHadalCarving(GenerationContext context) {
    return isHadal(context.biomeSource()) && context.heightAccessor().getMinBuildHeight() == Depth.BEYOND;
  }

  /**
   * Predicted first block above the solid ocean floor, in OCEAN_FLOOR_WG coordinates.
   * Applies the Hadal cut only under ocean water. Returns the generator's base height
   * elsewhere. This estimate excludes later features, structures and player edits.
   */
  public static int oceanFloorY(GenerationContext context, int x, int z) {
    int base = OceanFloor.baseY(context, x, z);
    if (!hasHadalCarving(context) || !OceanFloor.canCarve(context, x, z, base)) return base;
    var climate = context.randomState().sampler();
    int bed = HadalOcean.seabed(climate, x, z, (Strata) context.biomeSource());
    return OceanFloor.afterCut(base, bed);
  }

  /**
   * Conservative Hadal excavation test for an inclusive, ordered horizontal footprint.
   * Includes the carver's six-block roof margin and neighboring interpolation nodes.
   * For high structures pass a below-sea survey height (e.g. Y 54), since dry
   * samples resolve to sea level. False on other profiles. Does not test vanilla water.
   */
  public static boolean overlapsHadalOcean(BiomeSource source, Climate.Sampler climate,
      int minX, int minZ, int maxX, int maxZ, int roofY) {
    return source instanceof Strata terrain && terrain.hadal
        && HadalOcean.overlaps(climate, minX, minZ, maxX, maxZ, roofY, terrain);
  }
}
