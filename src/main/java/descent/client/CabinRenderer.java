package descent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import descent.*;
import java.io.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class CabinRenderer extends EntityRenderer<Lift> {
  private final Mesh cabin;

  private record Mesh(Rig rig, ResourceLocation skin, RenderType base, RenderType glow) {
    static Mesh load(ResourceManager resources, String id) {
      var tex = ResourceLocation.parse("descent:textures/entity/" + id + ".png");
      try (var in =
          resources.openAsReader(ResourceLocation.parse("descent:rigs/" + id + ".json"))) {
        return new Mesh(
            new Rig(id, in),
            tex,
            RenderType.entityCutoutNoCull(tex),
            RenderType.eyes(ResourceLocation.parse("descent:textures/entity/" + id + "_glow.png")));
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light) {
      pose.pushPose();
      pose.scale(1, -1, -1);
      rig.root.render(pose, buffers.getBuffer(base), light, OverlayTexture.NO_OVERLAY);
      rig.root.render(
          pose, buffers.getBuffer(glow), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
      pose.popPose();
    }
  }

  public static void register(IEventBus bus) {
    bus.addListener(CabinRenderer::registerModels);
  }

  private static void registerModels(EntityRenderersEvent.RegisterRenderers event) {
    event.registerEntityRenderer(Descent.LIFT.get(), CabinRenderer::new);
    event.registerBlockEntityRenderer(
        LiftWorks.SIGNS.get(),
        ctx -> {
          Font font = ctx.getFont();
          return (panel, partial, pose, buffers, light, overlay) -> {
            var direction = panel.getBlockState().getValue(LiftPanel.FACING);
            pose.pushPose();
            pose.translate(.5, .5, .5);
            pose.mulPose(Axis.YP.rotationDegrees(-direction.toYRot()));
            pose.translate(0, .154, .503);
            pose.scale(.009f, -.009f, .009f);
            String label = font.plainSubstrByWidth(panel.label(), 76);
            String y = "Y " + (panel.getBlockPos().getY() - 1);
            font.drawInBatch(
                y,
                -font.width(y) / 2f,
                -10,
                0xff89faff,
                false,
                pose.last().pose(),
                buffers,
                Font.DisplayMode.NORMAL,
                0,
                LightTexture.FULL_BRIGHT);
            font.drawInBatch(
                label,
                -font.width(label) / 2f,
                2,
                0xfffbd798,
                false,
                pose.last().pose(),
                buffers,
                Font.DisplayMode.NORMAL,
                0,
                LightTexture.FULL_BRIGHT);
            pose.popPose();
          };
        });
    if (ModList.get().isLoaded("create")) Spindle.register(event);
  }

  private static final class Spindle {
    static void register(EntityRenderersEvent.RegisterRenderers e) {
      e.registerBlockEntityRenderer(
          CreateWinch.TYPE.get(),
          ctx -> {
            var mesh =
                Mesh.load(
                    net.minecraft.client.Minecraft.getInstance().getResourceManager(), "spindle");
            return (drive, partial, pose, buffers, light, overlay) -> {
              pose.pushPose();
              pose.translate(.5, 0, .5);
              float time = (drive.getLevel().getGameTime() % 12000) + partial;
              mesh.rig.get("drum").yRot = time * drive.getSpeed() * (float) Math.PI / 600;
              mesh.draw(pose, buffers, light);
              pose.popPose();
            };
          });
    }
  }

  private CabinRenderer(EntityRendererProvider.Context ctx) {
    super(ctx);
    cabin = Mesh.load(ctx.getResourceManager(), "cabin");
  }

  @Override
  public ResourceLocation getTextureLocation(Lift car) {
    return cabin.skin;
  }

  @Override
  public void render(
      Lift car, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
    pose.pushPose();
    pose.mulPose(Axis.YP.rotationDegrees(180 - car.facing().toYRot()));
    float height = (float) (car.yo + partial * (car.getY() - car.yo));
    for (int i = 0; i < (car.wide() ? 2 : 1); i++) {
      cabin.rig.cabin(car.doors(partial), height, car.freight(), car.wide() && i == 0);
      cabin.rig.get("wallL").visible = i == 0;
      cabin.rig.get("wallR").visible = !car.wide() || i == 1;
      cabin.draw(pose, buffers, light);
      pose.translate(1, 0, 0);
    }
    pose.popPose();
    super.render(car, yaw, partial, pose, buffers, light);
  }
}
