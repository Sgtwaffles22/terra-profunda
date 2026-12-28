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
      draw(pose, buffers, light, -1);
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light, int tint) {
      pose.pushPose();
      pose.scale(1, -1, -1);
      rig.root.render(pose, buffers.getBuffer(base), light, OverlayTexture.NO_OVERLAY, tint);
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
    event.registerBlockEntityRenderer(
        Industry.TYPE.get(),
        ctx -> {
          var resources = net.minecraft.client.Minecraft.getInstance().getResourceManager();
          var cutter = Mesh.load(resources, "cutter");
          var flywheel = Mesh.load(resources, "flywheel");
          return (be, partial, pose, buffers, light, overlay) -> {
            boolean head = be.kind == Industry.Kind.ROTARY_HEAD;
            boolean on = be.getBlockState().getValue(Industry.ON);
            if (!head
                && (!on
                    || be.kind != Industry.Kind.DRILL_RIG && be.kind != Industry.Kind.TUNNEL_BORER))
              return;
            int r = head && on ? 2 : 0;
            var mesh = head ? cutter : flywheel;
            float turn = ((be.getLevel().getGameTime() % 1200) + partial) * (float) Math.PI / 8;
            for (int x = -r; x <= r; x++)
              for (int z = -r; z <= r; z++) {
                pose.pushPose();
                pose.translate(.5 + x, 0, .5 + z);
                mesh.rig.get("rotor").yRot = ((x + z) & 1) == 0 ? turn : -turn;
                mesh.draw(pose, buffers, light);
                pose.popPose();
              }
          };
        });
    if (ModList.get().isLoaded("create")) Spindle.register(event);
  }

  private static final class Spindle {
    static void register(EntityRenderersEvent.RegisterRenderers e) {
      e.registerBlockEntityRenderer(
          CrownDrive.TYPE.get(),
          ctx -> {
            var mesh =
                Mesh.load(
                    net.minecraft.client.Minecraft.getInstance().getResourceManager(), "crown");
            return (drive, partial, pose, buffers, light, overlay) -> {
              pose.pushPose();
              pose.translate(.5, 0, .5);
              mesh.rig.get("rotor").yRot =
                  ((drive.getLevel().getGameTime() % 12000) + partial)
                      * drive.getSpeed()
                      * (float) Math.PI
                      / 600;
              mesh.draw(pose, buffers, light);
              pose.popPose();
            };
          });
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
    for (int i = 0; i < car.lanes(); i++) {
      cabin.rig.cabin(car.doors(partial), height, car.freight(), i + 1 < car.lanes());
      cabin.rig.get("wallL").visible = i == 0;
      cabin.rig.get("wallR").visible = i + 1 == car.lanes();
      if (car.braked()) cabin.rig.get("brake").y += 1.5f;
      cabin.draw(pose, buffers, light, car.paint() | 0xff000000);
      pose.translate(1, 0, 0);
    }
    pose.popPose();
    super.render(car, yaw, partial, pose, buffers, light);
  }
}
