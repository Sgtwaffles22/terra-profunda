package descent.client;

import descent.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.*;

/** Sample a real seed-bound climate in slices. No chunks, structures or block decoration. */
final class TerrainPreview {
  private static final int W = 66, H = 44;
  private final long seed;
  private final int mode;
  private final int[] pixels = new int[W * H];
  private final Strata source;
  private final Climate.Sampler climate;
  private int cursor;

  TerrainPreview(RegistryAccess access, TerrainScreen.Draft draft, long seed, int mode) {
    this.mode = mode;
    this.seed = seed;
    Strata selected = null;
    Climate.Sampler sampler = null;
    try {
      var preset =
          access
              .registryOrThrow(Registries.WORLD_PRESET)
              .get(
                  ResourceLocation.parse(
                      "descent:"
                          + (draft.size() == 0 ? "hadal" : "large_oceans")
                          + (draft.integrated() ? "" : "_vanilla")));
      var dims =
          draft
              .options()
              .apply(access, preset.createWorldDimensions(), draft.size(), draft.integrated());
      var gen = (NoiseBasedChunkGenerator) dims.overworld();
      selected = (Strata) gen.getBiomeSource();
      sampler =
          RandomState.create(
                  selected.oceanSettings(gen.generatorSettings().value()),
                  access.registryOrThrow(Registries.NOISE).asLookup(),
                  seed)
              .sampler();
    } catch (RuntimeException error) {
      com.mojang.logging.LogUtils.getLogger().warn("Preview unavailable for this registry", error);
    }
    source = selected;
    climate = sampler;
  }

  boolean available() {
    return climate != null;
  }

  private void column(int i) {
    int u = i % W, v = i / W, x = (u - W / 2) * 62, z = mode == 2 ? 0 : (v - H / 2) * 94;
    var point = new DensityFunction.SinglePointContext(x, 64, z);
    double c = climate.continentalness().compute(point);
    int h =
        c < -.19
            ? Math.min(53, HadalOcean.seabed(climate, x, z, source))
            : Relief.height(seed, x, z, 64 + (int) Math.min(108, (c + .19) * 84), source.geo);
    if (h < 56 && source.options.islands()) {
      int peak = Relief.distant(source, climate, seed, x, z, h + 1);
      if (peak > 63) h = peak - 1;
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
        int y = 319 - row * 54;
        int color =
            y > h
                ? (y < 63 ? 0x195686 : 0x99dafa)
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
              ? (0x0d2243 + ((int) (Math.clamp(1 + h / 1728., 0, 1) * 115) << 8))
              : mode == 1
                  ? 0x716e5d
                  : h > 175 ? 0xd6d9dd : h > 125 ? 0x918675 : h > 82 ? 0x447756 : 0x87aa72;
      pixels[i] = 0xff000000 | rgb;
    }
  }

  void draw(GuiGraphics gr, int x, int y) {
    if (climate == null) return;
    long stop = System.nanoTime() + 1500000;
    while (cursor < (mode == 2 ? W : W * H) && System.nanoTime() < stop) column(cursor++);
    for (int row = 0; row < H; row++)
      for (int start = 0, end; start < W; start = end) {
        int rgb = pixels[row * W + start];
        end = start + 1;
        while (end < W && pixels[row * W + end] == rgb) end++;
        if (rgb != 0) gr.fill(x + start * 2, y + row * 2, x + end * 2, y + row * 2 + 2, rgb);
      }
  }
}
