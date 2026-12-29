package descent.client;

import com.mojang.blaze3d.vertex.*;
import descent.VerticalRender;
import descent.gear.BelayReel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Submit just the active rope to the existing leash batch. Uses coordinates only, never a block
 * scan.
 */
final class TetherRenderer {
  static void register() {
    NeoForge.EVENT_BUS.addListener(TetherRenderer::other);
    NeoForge.EVENT_BUS.addListener(TetherRenderer::first);
  }

  static boolean right(Player p, BelayReel.Line line) {
    return (p.getMainArm() == HumanoidArm.RIGHT) == (line.hand == InteractionHand.MAIN_HAND);
  }

  private static BelayReel.Line active(Player p) {
    if (p == null
        || p.isInvisible()
        || !p.isUsingItem()
        || !(p.getUseItem().getItem() instanceof BelayReel)) return null;
    return BelayReel.line(p);
  }

  static void other(RenderPlayerEvent.Post e) {
    Player p = e.getEntity();
    var l = active(p);
    if (l == null) return;
    float a = e.getPartialTick();
    var pos = p.getPosition(a);
    double yaw = Math.toRadians(Mth.rotLerp(a, p.yBodyRotO, p.yBodyRot));
    double tilt = VerticalRender.gearMotion() ? Math.toRadians(p.getViewXRot(a)) * .46 : 0;
    double forward = .45 * Math.cos(tilt);
    double reach = right(p, l) ? -.31 : .31;
    var start =
        new Vec3(
            reach * Math.cos(yaw) - forward * Math.sin(yaw),
            p.getEyeHeight() - .46 - .45 * Math.sin(tilt),
            reach * Math.sin(yaw) + forward * Math.cos(yaw));
    draw(
        e.getPoseStack().last().pose(),
        e.getMultiBufferSource(),
        start,
        l.end().subtract(pos),
        e.getPackedLight(),
        p.isShiftKeyDown(),
        payout(l, pos.y));
  }

  static void first(RenderLevelStageEvent e) {
    if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || e.getCamera().isDetached())
      return;
    var mc = Minecraft.getInstance();
    var p = mc.player;
    var l = active(p);
    if (l == null || e.getCamera().getEntity() != p || mc.options.hideGui) return;
    var cam = e.getCamera();
    var start =
        new Vec3(cam.getLookVector())
            .scale(.48)
            .add(new Vec3(cam.getLeftVector()).scale(right(p, l) ? -.23 : .23))
            .add(new Vec3(cam.getUpVector()).scale(-.19));
    draw(
        e.getPoseStack().last().pose(),
        mc.renderBuffers().bufferSource(),
        start,
        l.end().subtract(cam.getPosition()),
        LightTexture.pack(10, 6),
        p.isShiftKeyDown(),
        payout(l, cam.getPosition().y - p.getEyeHeight()));
  }

  // Drive braid position with the existing anchor and interpolated player position.
  // Holding a brake leaves the weave still, even while the player turns the camera.
  private static double payout(BelayReel.Line line, double y) {
    return VerticalRender.gearMotion() ? Math.max(0, line.start - y) : 0;
  }

  static void draw(
      Matrix4f matrix,
      MultiBufferSource source,
      Vec3 start,
      Vec3 end,
      int light,
      boolean taut,
      double paid) {
    var v = end.subtract(start);
    double dist = v.length();
    if (dist < .12 || dist > 48) return;
    double flat = Math.hypot(v.x, v.z);
    double w = .018;
    double sx = flat < .001 ? w : -v.z / flat * w, sz = flat < .001 ? 0 : v.x / flat * w;
    // Two continuous strips. Traversing back from the anchor avoids connecting separate ropes.
    double tx = sz * v.y / dist, tz = -sx * v.y / dist, ty = (sx * v.z - sz * v.x) / dist;
    var consumer = source.getBuffer(RenderType.leash());
    int steps = Math.clamp((int) (dist * 7), 20, 72);
    double sag = Math.min(.25, flat * .048) / (1 + paid * .24) * (taut ? .12 : 1);
    double slide = paid * 7;
    for (int i = 0; i <= (steps + 1) * 2 - 1; i++) {
      boolean back = i > steps;
      int n = back ? 2 * steps + 1 - i : i;
      double t = (double) n / steps;
      double x = start.x + v.x * t,
          y = start.y + v.y * t - 4 * t * (1 - t) * sag,
          z = start.z + v.z * t;
      double ax = back ? tx : sx, ay = back ? ty : 0, az = back ? tz : sz;
      // Offset the two sides of each band to show a braided diagonal. A dark
      // ferrule holds the final turn at the anchor. Keep both strips in one batch.
      double phase = n - slide;
      double wave = Math.abs(phase - 2 * Math.floor(phase / 2) - 1);
      boolean ferrule = n >= steps - 1;
      for (int side = -1; side <= 1; side += 2) {
        int shade = (int) ((side == 1 ? wave : 1 - wave) * 58) + (back ? 11 : 0);
        consumer
            .addVertex(
                matrix, (float) (x + ax * side), (float) (y + ay * side), (float) (z + az * side))
            .setColor(
                ferrule ? 84 : 245 - shade,
                ferrule ? 126 : 192 - shade,
                ferrule ? 121 : 110 - shade,
                255)
            .setLight(light);
      }
    }
  }
}
