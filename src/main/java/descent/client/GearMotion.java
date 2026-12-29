package descent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import descent.gear.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

/** Small, deterministic curves shared by both arms. Only a use or a swing animates a grip. */
public final class GearMotion {
  private GearMotion() {}

  public enum Gesture {
    THRUST,
    STRIKE,
    CHOP,
    SLICE,
    RAKE,
    SCOOP,
    CHIP,
    REEL,
    READ,
    IDLE
  }

  public static Gesture kind(ItemStack stack) {
    var item = stack.getItem();
    if (item instanceof Equipment.Pike) return Gesture.THRUST;
    if (item instanceof Equipment.Hammer) return Gesture.STRIKE;
    if (item instanceof BelayReel) return Gesture.REEL;
    if (item instanceof descent.gear.Instruments.Gauge) return Gesture.READ;
    if (item instanceof AxeItem) return Gesture.CHOP;
    if (item instanceof SwordItem) return Gesture.SLICE;
    if (item instanceof HoeItem) return Gesture.RAKE;
    if (item instanceof ShovelItem) return Gesture.SCOOP;
    if (item instanceof PickaxeItem) return Gesture.CHIP;
    return Gesture.IDLE;
  }

  private static float smooth(float t) {
    t = Math.clamp(t, 0, 1);
    return t * t * (3 - 2 * t);
  }

  // At every keyframe the velocity is zero on both sides, even on repeating mining strokes.
  private static float peak(float t, float start, float apex, float end) {
    return t < apex ? smooth((t - start) / (apex - start)) : smooth((end - t) / (end - apex));
  }

  public static float thrust(float t) {
    return peak(t, .15f, .4f, 1) - .17f * peak(t, 0, .1f, .2f);
  }

  public static float impact(float t) {
    return -.43f * peak(t, 0, .21f, .4f)
        + peak(t, .32f, .66f, 1)
        - .14f * peak(t, .72f, .82f, .96f);
  }

  static int actionFrame(Gesture gesture, float t) {
    return switch (gesture) {
      case THRUST -> Math.max(0, Math.round(3 * thrust(t)));
      case STRIKE -> Math.round(2 * peak(t, .43f, .65f, .92f));
      // The display text gives the precise reading. Sweep to full scale, then settle.
      case READ ->
          t < 0 || t >= 1
              ? 0
              : 1 + Math.round(6 * Math.min(smooth(t / .37f), smooth((1 - t) / .27f)));
      default -> 0;
    };
  }

  // Visual timing only. Both endpoints and the actual server attack speed stay fixed.
  static float timing(String name, float t) {
    if (name == null) return t;
    float bias = name.startsWith("abyssal_") ? -.23f : name.startsWith("rimeguard_") ? .19f : 0;
    return t + bias * t * (1 - t);
  }

  static float inspection(float cooldown) {
    return Math.min(cooldown, 1 - cooldown) * 40;
  }

  public static boolean first(
      Gesture gesture, PoseStack pose, int hand, float equip, float swing, float use) {
    if (gesture == Gesture.IDLE) return false;
    float base = -.52f - .6f * equip;
    if (gesture == Gesture.READ || gesture == Gesture.REEL) {
      if (use <= 0) return false;
      float lift = smooth(use / 5);
      boolean reel = gesture == Gesture.REEL;
      float wind = reel ? (float) Math.sin(use * Math.PI / 8) * lift : 0;
      pose.translate(
          hand * (.56f - (reel ? .012f : .235f) * lift),
          base + (reel ? .018f : .15f) * lift + .008f * wind,
          -.72f - (reel ? .063f : .02f) * lift);
      pose.mulPose(Axis.YP.rotationDegrees(hand * lift * (reel ? 4 : 16)));
      pose.mulPose(Axis.ZP.rotationDegrees(hand * ((reel ? 6 : -5) * lift + wind * 2)));
      return true;
    }
    if (swing <= 0 && gesture != Gesture.THRUST) return false;
    float aim = peak(swing, 0, .45f, 1);
    if (gesture == Gesture.THRUST) {
      float reach = thrust(swing);
      pose.translate(hand * (.56f - .31f * aim), base + .219f * aim, -.72f - .29f * reach);
      pose.mulPose(Axis.XP.rotationDegrees(-29 - 25 * aim));
      pose.mulPose(Axis.YP.rotationDegrees(hand * (6 + 7 * reach)));
      pose.mulPose(Axis.ZP.rotationDegrees(hand * (5 * peak(swing, .45f, .66f, 1) - 6 * reach)));
      return true;
    }

    float set = peak(swing, 0, .2f, .42f), hit = impact(swing), follow = peak(swing, .44f, .72f, 1);
    float inward, rise, reach, yaw, pitch, roll;
    switch (gesture) {
      case SLICE -> {
        float cut = peak(swing, .14f, .54f, 1);
        inward = .315f * cut - .018f * set;
        rise = .07f * set - .046f * follow;
        reach = .135f * cut;
        yaw = 36 * cut - 9 * set;
        pitch = -18 * cut + 10 * set;
        roll = 14 * set - 48 * cut - 16 * follow;
      }
      case STRIKE -> {
        inward = .284f * aim;
        rise = .055f * set - .067f * hit;
        reach = .095f * hit + .125f * set;
        yaw = 10 * aim;
        pitch = -63 * hit;
        roll = -14 * aim + 7 * follow;
      }
      case CHOP -> {
        float chop = peak(swing, .22f, .56f, 1);
        inward = .19f * chop;
        rise = .044f * set - .063f * chop;
        reach = .1f * chop;
        yaw = 19 * chop - 5 * set;
        pitch = 21 * set - 49 * chop;
        roll = -25 * chop + 5 * follow;
      }
      case CHIP -> {
        float chip = peak(swing, .19f, .51f, 1) - .18f * peak(swing, .53f, .68f, .84f);
        inward = .15f * aim;
        rise = .029f * set - .052f * chip;
        reach = .108f * chip + .055f * set;
        yaw = 9 * chip;
        pitch = 16 * set - 47 * chip;
        roll = -9 * aim;
      }
      case SCOOP -> {
        float dig = peak(swing, .07f, .42f, .78f);
        inward = .12f * dig + .09f * follow;
        rise = .091f * follow - .074f * dig;
        reach = .14f * dig - .04f * follow;
        yaw = 15 * follow;
        pitch = -36 * dig + 11 * follow;
        roll = -24 * follow;
      }
      case RAKE -> {
        float pull = peak(swing, .26f, .63f, 1);
        inward = .19f * aim;
        rise = -.055f * pull;
        reach = .14f * aim - .14f * follow;
        yaw = 13 * pull;
        pitch = -35 * pull + 11 * set;
        roll = -23 * aim + 8 * follow;
      }
      default -> {
        return false;
      }
    }
    pose.translate(hand * (.56f - inward), base + rise, -.72f - reach);
    pose.mulPose(Axis.YP.rotationDegrees(hand * yaw));
    pose.mulPose(Axis.XP.rotationDegrees(pitch));
    pose.mulPose(Axis.ZP.rotationDegrees(hand * roll));
    return true;
  }

  public static void third(PlayerModel<?> model, Player p, float age) {
    if (!descent.VerticalRender.gearMotion()
        || p.isSwimming()
        || p.isFallFlying()
        || p.isSleeping()
        || p.isAutoSpinAttack()
        || p.isPassenger() && p.isUsingItem()) return;
    if (p.isUsingItem() && !(p.getUseItem().getItem() instanceof BelayReel)) return;
    arm(model, p, InteractionHand.MAIN_HAND, age);
    arm(model, p, InteractionHand.OFF_HAND, age);
  }

  private static void arm(PlayerModel<?> model, Player p, InteractionHand hand, float age) {
    var stack = p.getItemInHand(hand);
    String name = GearClient.name(stack.getItem());
    if (name == null) return;
    var kind = kind(stack);
    boolean using = p.isUsingItem() && p.getUsedItemHand() == hand;
    boolean active = hand == (p.swingingArm == null ? InteractionHand.MAIN_HAND : p.swingingArm);
    float swing = active ? timing(name, model.attackTime) : 0;
    float use = using ? p.getTicksUsingItem() + Math.clamp(age - p.tickCount, 0, 1) : 0;
    if (kind == Gesture.READ)
      use =
          inspection(
              p.getCooldowns()
                  .getCooldownPercent(stack.getItem(), Math.clamp(age - p.tickCount, 0, 1)));
    boolean right = (p.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
    var arm = right ? model.rightArm : model.leftArm;
    if (poseArm(kind, arm, right ? 1 : -1, swing, model.head.xRot, use))
      (right ? model.rightSleeve : model.leftSleeve).copyFrom(arm);
  }

  static boolean poseArm(
      Gesture kind, ModelPart arm, int hand, float swing, float pitch, float use) {
    if (use > 0 && (kind == Gesture.REEL || kind == Gesture.READ)) {
      boolean reel = kind == Gesture.REEL;
      float lift = smooth(use / 5);
      float target =
          reel
              ? -1.19f + pitch * .46f + (float) Math.sin(use * Math.PI / 8) * .036f
              : -1.45f + pitch * .52f;
      arm.xRot += (target - arm.xRot) * lift;
      arm.yRot += (-hand * (reel ? .21f : .36f) - arm.yRot) * lift;
      arm.zRot += (hand * (reel ? .065f : .21f) - arm.zRot) * lift;
      return true;
    }
    float aim = peak(swing, 0, .45f, 1);
    if (kind == Gesture.THRUST) {
      float v = thrust(swing);
      arm.xRot = -.89f + pitch * .7f - .235f * aim - .142f * v;
      arm.yRot = -hand * (.1f + .12f * aim);
      arm.zRot = hand * .065f;
      arm.z -= v * 1.8f;
      return true;
    }
    if (swing <= 0 || swing >= 1) return false;
    float lift = peak(swing, 0, .21f, .45f), follow = peak(swing, .42f, .73f, 1);
    float angle, side, roll;
    switch (kind) {
      case STRIKE -> {
        angle = -1.42f - .51f * lift + .66f * impact(swing);
        side = -.23f;
        roll = .18f;
      }
      case CHIP -> {
        angle = -1.28f - .44f * lift + .49f * peak(swing, .19f, .51f, 1) - .17f * follow;
        side = -.1f;
        roll = .07f;
      }
      case CHOP -> {
        angle = -1.38f - .46f * lift + .55f * peak(swing, .22f, .56f, 1);
        side = -.25f;
        roll = .18f;
      }
      case SLICE -> {
        angle = -1.31f + .23f * follow;
        side = .27f * lift - .58f * aim;
        roll = .3f * aim;
      }
      case RAKE -> {
        angle = -1.21f + .62f * follow;
        side = -.22f;
        roll = .25f;
      }
      case SCOOP -> {
        angle = -.78f - .58f * follow;
        side = -.28f;
        roll = .25f * follow;
      }
      case READ -> {
        angle = -1.42f;
        side = -.24f;
        roll = .15f;
      }
      default -> {
        return false;
      }
    }
    // Preserve the incoming vanilla walk at both ends. Only blend the active arm.
    float mix = Math.min(smooth(swing / .18f), smooth((1 - swing) / .26f));
    arm.xRot += (angle + pitch * .58f - arm.xRot) * mix;
    arm.yRot += (hand * side - arm.yRot) * mix;
    arm.zRot += (hand * roll - arm.zRot) * mix;
    return true;
  }
}
