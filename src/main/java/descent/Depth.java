package descent;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

/** The saved dimension type fixes the section origin for the lifetime of a world. */
public final class Depth {
  public static final int ORIGINAL = -2000, BEYOND = -2032;
  private static final ResourceKey<DimensionType> LEGACY = key("deep"), EXPANDED = key("beyond");

  private static ResourceKey<DimensionType> key(String name) {
    return ResourceKey.create(
        Registries.DIMENSION_TYPE, ResourceLocation.fromNamespaceAndPath("descent", name));
  }

  public static boolean supported(int y) {
    return y == ORIGINAL || y == BEYOND;
  }

  public static boolean matches(Level l) {
    var type = l.dimensionTypeRegistration();
    return type.is(LEGACY) || type.is(EXPANDED);
  }

  private Depth() {}
}
