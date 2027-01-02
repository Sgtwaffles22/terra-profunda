package terra;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/** The saved dimension type fixes the section origin for the lifetime of a world. */
public final class Depth {
  public static final int ORIGINAL = -2000, BEYOND = -2032;
  private static final ResourceKey<DimensionType> LEGACY = key("deep"),
      EXPANDED = key("beyond"),
      OCEAN = key("hadal"),
      SEPARATE = key("hadal_vanilla");
  public static final int HADAL_TOP = BEYOND + 255;

  private static final java.util.List<ResourceKey<DimensionType>> INTEGRATED =
      java.util.List.of(
          OCEAN, key("hadal_320"), key("hadal_384"), key("hadal_448"), key("hadal_512"));

  private static final ResourceKey<DimensionType> SKY_SEPARATE = key("ascension_vanilla");
  private static final java.util.List<ResourceKey<DimensionType>> SKY =
      java.util.List.of(
          key("ascension"),
          key("ascension_320"),
          key("ascension_384"),
          key("ascension_448"),
          key("ascension_512"));

  private static final ResourceKey<DimensionType> COMPACT_SEPARATE =
      key("ascension_compact_vanilla");
  private static final java.util.List<ResourceKey<DimensionType>> COMPACT =
      java.util.List.of(
          key("ascension_compact"),
          key("ascension_compact_320"),
          key("ascension_compact_384"),
          key("ascension_compact_448"),
          key("ascension_compact_512"));

  public static boolean compact(Level level) {
    var type = level.dimensionTypeRegistration();
    return type.is(COMPACT_SEPARATE) || type.unwrapKey().filter(COMPACT::contains).isPresent();
  }

  public static ResourceKey<DimensionType> skyType(
      boolean integrated, int thickness, Ascension mountains) {
    if (mountains.compact)
      return integrated ? COMPACT.get((thickness - 256) / 64) : COMPACT_SEPARATE;
    return integrated ? SKY.get((thickness - 256) / 64) : SKY_SEPARATE;
  }

  public static boolean ascension(Level level) {
    var type = level.dimensionTypeRegistration();
    return compact(level)
        || type.is(SKY_SEPARATE)
        || type.unwrapKey().filter(SKY::contains).isPresent();
  }

  // A registry key is synced to the client even when it has no generator.
  public static ResourceKey<DimensionType> type(boolean integrated, int thickness) {
    return integrated ? INTEGRATED.get((thickness - 256) / 64) : SEPARATE;
  }

  private static int step(Level level) {
    var key = level.dimensionTypeRegistration().unwrapKey();
    return key.map(
            k -> Math.max(COMPACT.indexOf(k), Math.max(INTEGRATED.indexOf(k), SKY.indexOf(k))))
        .orElse(-1);
  }

  public static boolean hadal(Level level) {
    return step(level) >= 0 || separate(level);
  }

  public static boolean separate(Level level) {
    return level.dimensionTypeRegistration().is(SEPARATE)
        || level.dimensionTypeRegistration().is(SKY_SEPARATE)
        || level.dimensionTypeRegistration().is(COMPACT_SEPARATE);
  }

  public static int netherTop(Level level) {
    if (separate(level)) return BEYOND - 1;
    int n = step(level);
    return n < 0 ? -1000 : HADAL_TOP + 64 * n;
  }

  private static ResourceKey<DimensionType> key(String name) {
    return ResourceKey.create(
        Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath("terra", name));
  }

  public static boolean supported(int y) {
    return y == ORIGINAL || y == BEYOND;
  }

  public static boolean matches(Level l) {
    var type = l.dimensionTypeRegistration();
    return type.is(OCEAN) || separate(l) || type.is(LEGACY) || type.is(EXPANDED) || step(l) >= 0;
  }

  private Depth() {}
}
