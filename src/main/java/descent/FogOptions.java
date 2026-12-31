package descent;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client distances in blocks. Zero delegates the entire fog range to Minecraft. */
public record FogOptions(int caves, int caveStart, int nether, int netherStart) {
  public static final int MAX = 512;
  public static final FogOptions DEFAULT = new FogOptions(0, 65, 0, 25);
  private static ModConfigSpec.IntValue caveDistance, cavePercent, netherDistance, netherPercent;

  static void configure(ModConfigSpec.Builder builder) {
    builder.push("fog");
    caveDistance = distance(builder, "caveDistance");
    cavePercent = percentage(builder, "caveStartPercent", DEFAULT.caveStart);
    netherDistance = distance(builder, "integratedNetherDistance");
    netherPercent = percentage(builder, "integratedNetherStartPercent", DEFAULT.netherStart);
    builder.pop();
  }

  private static ModConfigSpec.IntValue distance(ModConfigSpec.Builder b, String key) {
    return b.comment("End of the fog fade in blocks, limited by visible terrain. 0 uses vanilla.")
        .defineInRange(key, 0, 0, MAX);
  }

  private static ModConfigSpec.IntValue percentage(ModConfigSpec.Builder b, String key, int value) {
    return b.comment("Start of the fade as a percentage of the custom distance.")
        .defineInRange(key, value, 0, 95);
  }

  public static FogOptions current() {
    return VerticalRender.loaded()
        ? new FogOptions(caveDistance.get(), cavePercent.get(), netherDistance.get(), netherPercent.get())
        : DEFAULT;
  }

  void apply() {
    caveDistance.set(caves);
    cavePercent.set(caveStart);
    netherDistance.set(nether);
    netherPercent.set(netherStart);
  }

  public record Fade(float start, float end) {}

  /** A vanilla region never inherits its neighbour's override. */
  public Fade fade(boolean integrated, double aboveEntrance, float distance, int sections) {
    if ((integrated ? nether : caves) == 0 || distance <= 0) return null;
    float limit = sections == 0 ? distance : Math.min(distance, 16f * sections);
    float edge = Math.max(limit * .75f, limit - 16f);
    float far = Math.min(edge, integrated ? nether : caves);
    float near = far * (integrated ? netherStart : caveStart) / 100f;
    // Only blend within the 64 blocks above a real Hadal entrance with both overrides on.
    if (!integrated && nether > 0 && aboveEntrance >= 0 && aboveEntrance < 64) {
      float t = 1f - (float) aboveEntrance / 64f;
      float weight = t * t * (3 - 2 * t);
      float lower = Math.min(edge, nether);
      near += (lower * netherStart / 100f - near) * weight;
      far += (lower - far) * weight;
    }
    return new Fade(near, far);
  }
}
