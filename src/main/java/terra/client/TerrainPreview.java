package terra.client;

import terra.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.*;

/** Sample a real seed-bound climate in slices. No chunks, structures or block decoration. */
final class TerrainPreview {
  static final int W = 66, H = 44;
  private final long seed;
  private final int mode;
  private final int[] pixels = new int[W * H];
  private final Strata source;
  private final Climate.Sampler climate;
  private NoiseBasedChunkGenerator terrain;
  private RandomState state;
  private int cursor;
  private int centerX, centerZ, step = 64;
  private final int[] elevations = new int[W * H];

  void pan(int x, int z, int scale) {
    cursor = 0;
    centerX = x;
    centerZ = z;
    step = scale;
    java.util.Arrays.fill(pixels, 0);
  }

  String location(int u, int v) {
    int i = u + v * W;
    if (i >= cursor) return "Sampling terrain...";
    int x = centerX + (u - W / 2) * step, z = centerZ + (v - H / 2) * step;
    return "X " + x + "   Z " + z + "   Y ~" + elevations[i];
  }

  TerrainPreview(
      RegistryAccess access,
      WorldChoices.Family family,
      TerrainScreen.Draft draft,
      long seed,
      int mode) {
    this.mode = mode;
    this.seed = seed;
    Strata selected = null;
    Climate.Sampler sampler = null;
    if (access == null) {
      source = null;
      climate = null;
      return;
    }
    try {
      var preset =
          access
              .registryOrThrow(Registries.WORLD_PRESET)
              .get(ResourceLocation.parse(family.key(draft.size() > 0, draft.integrated())));
      var dims =
          draft
              .options()
              .apply(access, preset.createWorldDimensions(), draft.size(), draft.integrated());
      var gen = (NoiseBasedChunkGenerator) dims.overworld();
      selected = (Strata) gen.getBiomeSource();
      terrain = gen;
      state = RandomState.create(
                  selected.oceanSettings(gen.generatorSettings().value()),
                  access.registryOrThrow(Registries.NOISE).asLookup(),
                  seed);
      sampler = state.sampler();
    } catch (RuntimeException error) {
      com.mojang.logging.LogUtils.getLogger().warn("Preview unavailable for this registry", error);
    }
    source = selected;
    climate = sampler;
  }

  boolean available() {
    return climate != null;
  }

  int sliceY(int row) {
    int top = source != null && source.ascension ? source.mountains.ceiling - 1 : 319;
    return top - Math.round(row * ((top + 2032f) / (H - 1)));
  }

  private void column(int i) {
    int u = i % W, v = i / W, x = (u - W / 2) * 62, z = mode == 2 ? 0 : (v - H / 2) * 94;
    if (mode >= 3) {
      x = centerX + (u - W / 2) * step;
      z = centerZ + (v - H / 2) * step;
    }
    var point = new DensityFunction.SinglePointContext(x, 64, z);
    double c = climate.continentalness().compute(point);
    int h =
        c < -.19
            ? Math.min(53, HadalOcean.seabed(climate, x, z, source))
            : Math.clamp((int) Math.round(64 + 128 * climate.depth().compute(point)), 63, 319);
    var mountain = source.ascension ? source.mountains.terrainProfile(terrain, state, x, z) : null;
    if (mountain != null && mountain.surface() > 0) h = Math.max(h, mountain.surface());
    if (mode >= 3) {
      if (mountain != null && (mountain.inlet() || mountain.outlet())) h = mountain.surface();
      elevations[i] = h;
    }
    if (mode == 2) {
      int rock =
          switch (Relief.region(seed, x, z, source.geo)) {
            case FAULT -> 0x51382a;
            case GRANITE -> 0xa26b5d;
            case LIMESTONE -> 0xd3c9b1;
            case CRYSTALLINE -> 0x8367ab;
            case ABYSSAL -> 0x334255;
            case VOLCANIC -> 0x644038;
            default -> 0xa18d75;
          };
      for (int row = 0; row < H; row++) {
        int y = sliceY(row);
        int color =
            y > h
                ? (y < 63 ? 0x195686 : 0x99dafa)
                : mountain != null && y > mountain.bed() && y <= mountain.surface()
                    ? 0x267e98
                    : source.integrated && y <= source.top() ? 0xb34422 : rock;
        if (y <= h && y < -64 && y > source.top()) {
          double hollow = Math.cos(y * .041 + x * .019 + seed % 15) + Math.sin(x * .024 - y * .012);
          if (hollow
              > 2.1
                  - .54 * (source.options.frequency() * .01)
                  - .2 * source.options.caves()
                  - .12 * source.geo.scale(Geology.Field.LINKS)) color = 0x0b121d;
        }
        if (y <= h
            && y < -64
            && y > source.top()
            && source.options.rivers()
            && source.geo.get(Geology.Field.RIVERS) > 0
            && (Math.abs(y + 264) < 27 || Math.abs(y + 762) < 27 || Math.abs(y + 1304) < 27))
          color = 0x267e98;
        pixels[row * W + u] = 0xff000000 | color;
      }
    } else {
      int rgb =
          h < 63
              ? (0x0b224b + (int) (Math.clamp(1 + h / 1728., 0, 1) * 78) * 0x0101)
              : mode == 1
                  ? 0x716e5d
                  : mountain != null && mountain.bed() > 0 && h == mountain.surface()
                      ? mountain.bed() < h
                          ? 0x267e98
                          : mountain.meadow()
                              ? 0x78a851
                              : mountain.glacier() > 0 || h > mountain.ice()
                                  ? 0x9bd7ed
                                  : h > mountain.snow()
                                      ? 0xeff6ff
                                      : h > mountain.trees() ? 0x918675 : 0x447756
                      : h > 175 ? 0xd6d9dd : h > 125 ? 0x918675 : h > 82 ? 0x447756 : 0x87aa72;
      if (mode >= 3 && mountain != null) {
        int f = mountain.feature();
        if (mountain.outlet() || mountain.inlet()) rgb = 0x4dcbd2;
        else if (f == 27) rgb = 0xd68950;
        else if (f >= 1 && f <= 4 || f == 19) rgb = 0xb74727;
      }
      if (mode >= 3 && v > 0) {
        int delta = Math.clamp((h - elevations[i - W]) * 32 / step, -25, 25);
        rgb =
            (Math.clamp((rgb >> 16) + delta, 0, 255) << 16)
                | (Math.clamp(((rgb >> 8) & 255) + delta, 0, 255) << 8)
                | Math.clamp((rgb & 255) + delta, 0, 255);
      }
      pixels[i] = 0xff000000 | rgb;
    }
  }

  void draw(GuiGraphics gr, int x, int y) {
    if (climate == null) return;
    long stop = System.nanoTime() + (mode >= 3 ? 3500000 : 1500000);
    while (cursor < (mode == 2 ? W : W * H) && System.nanoTime() < stop) column(cursor++);
    int size = mode == 3 ? 3 : 2;
    for (int row = 0; row < H; row++)
      for (int start = 0, end; start < W; start = end) {
        int rgb = pixels[row * W + start];
        end = start + 1;
        while (end < W && pixels[row * W + end] == rgb) end++;
        if (rgb != 0)
          gr.fill(x + start * size, y + row * size, x + end * size, y + (row + 1) * size, rgb);
      }
  }
}
