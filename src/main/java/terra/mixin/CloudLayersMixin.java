package terra.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import terra.Depth;
import terra.client.AlpineWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
abstract class CloudLayersMixin {
  // Stay inside Minecraft's normal clouds pass so Off, shaders and the active target apply.
  @WrapOperation(
      method = "renderLevel",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/client/renderer/LevelRenderer;renderClouds(Lcom/mojang/blaze3d/vertex/PoseStack;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FDDD)V"),
      require = 0)
  private void ascension$clouds(
      LevelRenderer renderer,
      PoseStack stack,
      Matrix4f view,
      Matrix4f projection,
      float tick,
      double x,
      double y,
      double z,
      Operation<Void> original) {
    var level = Minecraft.getInstance().level;
    if (level == null || !Depth.ascension(level)) {
      original.call(renderer, stack, view, projection, tick, x, y, z);
      return;
    }
    // Use the nearest deck in each altitude interval. Minecraft keeps one mesh, so
    // rendering distant invisible layers as well would rebuild the buffer each frame.
    boolean compact = Depth.compact(level);
    float base = level.effects().getCloudHeight();
    if (!Float.isFinite(base)) return;
    double offset = compact ? AlpineWeather.offset(y, base) : y < 392 ? 0 : y < 858 ? 400 : 928;
    float alpha = compact ? AlpineWeather.opacity(y, base) : 1;
    if (alpha <= 0) return;
    float[] rgba = RenderSystem.getShaderColor();
    float r = rgba[0], g = rgba[1], b = rgba[2], a = rgba[3];
    if (alpha < 1) RenderSystem.setShaderColor(r, g, b, a * alpha);
    try {
      original.call(
          renderer, stack, view, projection, tick, x + offset * .39, y - offset, z + offset * .83);
    } finally {
      if (alpha < 1) RenderSystem.setShaderColor(r, g, b, a);
    }
  }
}
