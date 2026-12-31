package descent;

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

  // A registry key is synced to the client even when it has no generator.
  public static ResourceKey<DimensionType> type(boolean integrated, int thickness) {
    return integrated ? INTEGRATED.get((thickness - 256) / 64) : SEPARATE;
  }

  private static int step(Level level) {
    var key = level.dimensionTypeRegistration().unwrapKey();
    return key.isPresent() ? INTEGRATED.indexOf(key.get()) : -1;
  }

  public static boolean hadal(Level level) {
    return step(level) >= 0 || separate(level);
  }

  public static boolean separate(Level level) {
    return level.dimensionTypeRegistration().is(SEPARATE);
  }

  public static int netherTop(Level level) {
    if (separate(level)) return BEYOND - 1;
    int n = step(level);
    return n < 0 ? -1000 : HADAL_TOP + 64 * n;
  }

  private static ResourceKey<DimensionType> key(String name) {
    return ResourceKey.create(
        Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath("descent", name));
  }

  public static boolean supported(int y) {
    return y == ORIGINAL || y == BEYOND;
  }

  public static boolean matches(Level l) {
    var type = l.dimensionTypeRegistration();
    return type.is(OCEAN) || type.is(SEPARATE) || type.is(LEGACY) || type.is(EXPANDED) || step(l) > 0;
  }

  private Depth() {}
}
