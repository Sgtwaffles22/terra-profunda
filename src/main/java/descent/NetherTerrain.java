package descent;

import java.util.List;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.*;

/** Same seed and horizontal coordinates as the Nether. No second level or chunk loads. */
final class NetherTerrain {
  static final int SEA = -1952;
  private final Climate.Sampler climate;
  private final Climate.ParameterList<Holder<Biome>> parameters;
  private final DensityFunction density;
  private final int top;

  NetherTerrain(RegistryAccess access, long seed, int top, List<Holder<Biome>> allowed) {
    this.top = top;
    var state =
        RandomState.create(
            access
                .registryOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(NoiseGeneratorSettings.NETHER),
            access.registryOrThrow(Registries.NOISE).asLookup(),
            seed);
    climate = state.sampler();
    var entries =
        new MultiNoiseBiomeSourceParameterList(
                MultiNoiseBiomeSourceParameterList.Preset.NETHER,
                access.registryOrThrow(Registries.BIOME).asLookup())
            .parameters()
            .values();
    parameters =
        new Climate.ParameterList<>(
            entries.stream().filter(p -> allowed.contains(p.getSecond())).toList());
    // The vanilla router interpolates before squeezing. Extract that input to
    // preserve the exact zero crossing instead of interpolating clamped values.
    var field = state.router().finalDensity();
    DensityFunction[] raw = {null};
    field.mapAll(
        f -> {
          if (f instanceof DensityFunctions.MarkerOrMarked marker
              && f.equals(DensityFunctions.interpolated(marker.wrapped())))
            raw[0] = marker.wrapped();
          return f;
        });
    density = raw[0] == null ? field : raw[0];
  }

  private double height(int y) {
    // Keep the reef below the Nether and join its lava surface to vanilla sea level.
    return y <= SEA
        ? Math.max(0, (y + 1994) * 32. / 42.)
        : Math.min(128, 32. + (y - SEA) * 96. / (top + 1 - SEA));
  }

  private int biomeY(int y) {
    return (int) height(y * 4) >> 2;
  }

  Holder<Biome> biome(int x, int y, int z) {
    return parameters.findValue(climate.sample(x, biomeY(y), z));
  }

  // In one DH scratch chunk, several vertical quarts can resolve to the
  // exact same Nether coordinate. Keep the original order of findValue
  // calls, including its tie handling. Only reuse the climate input.
  final class Scratch {
    private final Climate.TargetPoint[] points = new Climate.TargetPoint[16];
    private final int[] heights = new int[16];

    Holder<Biome> biome(int x, int y, int z) {
      int i = (x & 3) | ((z & 3) << 2);
      int q = biomeY(y);
      if (points[i] == null || heights[i] != q) {
        points[i] = climate.sample(x, q, z);
        heights[i] = q;
      }
      return parameters.findValue(points[i]);
    }
  }

  void column(double[] grid, int index, int x, int z, Geology geology) {
    // Vanilla Nether cells are 4 by 8 by 4. Interpolate one vertical edge
    // at a time, then let Terrain interpolate across the shared X/Z lattice.
    int previous = -2;
    double lo = 0, hi = 0;
    for (int y = -2000; y <= top; y += 4, index += 25) {
      double v = height(y) / 8.;
      int i = Math.min(15, (int) v);
      if (previous != i) {
        lo =
            previous + 1 == i
                ? hi
                : density.compute(new DensityFunction.SinglePointContext(x, i * 8, z));
        hi = density.compute(new DensityFunction.SinglePointContext(x, i * 8 + 8, z));
        previous = i;
      }
      double value = -(lo + (hi - lo) * (v - i));
      if (geology.enabled) {
        value += (geology.scale(Geology.Field.VAULTS) - 1) * .5;
        value +=
            (geology.scale(Geology.Field.LAVA_SEAS) - 1) * Math.max(0, 1 - Math.abs(y - SEA) / 42.);
      }
      // Blend into the caves at the entrance without installing a bedrock ceiling.
      double weight = Relief.smooth((top - y) / 16.);
      grid[index] = weight * value;
    }
  }
}
