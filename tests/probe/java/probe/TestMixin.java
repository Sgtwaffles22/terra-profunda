package probe;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.*;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameTestServer.class)
abstract class TestMixin {
  // The GameTest preset disables all structure generation unless explicitly enabled.
  @Redirect(
      method = "lambda$create$1",
      at =
          @At(
              value = "FIELD",
              target =
                  "Lnet/minecraft/gametest/framework/GameTestServer;WORLD_OPTIONS:Lnet/minecraft/world/level/levelgen/WorldOptions;"))
  private static net.minecraft.world.level.levelgen.WorldOptions withStructures() {
    return new net.minecraft.world.level.levelgen.WorldOptions(
        Boolean.getBoolean("descentprobe.faults") ? 42L : Long.getLong("descentprobe.seed", 0L),
        !Boolean.getBoolean("descentprobe.gearoff"),
        false);
  }

  @Redirect(
      method = "lambda$create$1",
      at =
          @At(
              value = "FIELD",
              target =
                  "Lnet/minecraft/world/level/levelgen/presets/WorldPresets;FLAT:Lnet/minecraft/resources/ResourceKey;"))
  private static ResourceKey<WorldPreset> preset() {
    if (System.getProperty("descentprobe.terrain") != null)
      return ResourceKey.create(
          Registries.WORLD_PRESET, ResourceLocation.parse("descentprobe:custom"));
    if (Boolean.getBoolean("descentprobe.large"))
      return ResourceKey.create(
          Registries.WORLD_PRESET,
          ResourceLocation.parse(
              Boolean.getBoolean("descentprobe.separate")
                  ? "descent:large_oceans_vanilla"
                  : "descent:large_oceans"));
    return ResourceKey.create(
        Registries.WORLD_PRESET,
        ResourceLocation.parse(
            Boolean.getBoolean("descentprobe.separate")
                ? "descent:hadal_vanilla"
                : Boolean.getBoolean("descentprobe.hadal")
                    ? "descent:hadal"
                    : Boolean.getBoolean("descentprobe.beyond")
                        ? "descent:beyond"
                        : "descent:long_descent"));
  }

  @Inject(
      method = "initServer",
      at =
          @At(
              value = "INVOKE",
              target = "Lnet/minecraft/gametest/framework/GameTestServer;loadLevel()V",
              shift = At.Shift.AFTER))
  private void probe(CallbackInfoReturnable<Boolean> ci) {
    try {
      testmod.Probe.run(((GameTestServer) (Object) this).overworld());
      System.out.println("PROBE PASSED");
      System.exit(0);
    } catch (Throwable ex) {
      ex.printStackTrace();
      System.exit(3);
    }
  }
}
