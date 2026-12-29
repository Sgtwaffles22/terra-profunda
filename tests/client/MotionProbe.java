package descent.client;

import com.google.gson.*;
import com.mojang.blaze3d.vertex.PoseStack;
import descent.client.GearMotion.Gesture;
import java.io.*;
import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.block.model.ItemTransform;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Project the shipping rigs with Minecraft's item transforms and both handedness settings. */
public final class MotionProbe {
  private static final Map<String, Gesture> TYPES =
      Map.of(
          "sword",
          Gesture.SLICE,
          "pickaxe",
          Gesture.CHIP,
          "axe",
          Gesture.CHOP,
          "shovel",
          Gesture.SCOOP,
          "hoe",
          Gesture.RAKE);

  static void require(boolean b, String label) {
    if (!b) throw new AssertionError(label);
  }

  static Vector3f vec(JsonObject a, String k) {
    var v = a.getAsJsonArray(k);
    return new Vector3f(v.get(0).getAsFloat(), v.get(1).getAsFloat(), v.get(2).getAsFloat());
  }

  static JsonObject model(String id) throws IOException {
    try (var r =
        new InputStreamReader(
            Objects.requireNonNull(
                MotionProbe.class.getResourceAsStream(
                    "/assets/descent/models/item/rig/" + id + ".json")))) {
      return JsonParser.parseReader(r).getAsJsonObject();
    }
  }

  static List<Vector3f> corners(JsonObject data) {
    var points = new ArrayList<Vector3f>();
    for (var e : data.getAsJsonArray("elements")) {
      var a = vec(e.getAsJsonObject(), "from").sub(8, 8, 8).div(16);
      var b = vec(e.getAsJsonObject(), "to").sub(8, 8, 8).div(16);
      for (int i = 0; i < 8; i++)
        points.add(
            new Vector3f(
                (i & 1) == 0 ? a.x : b.x, (i & 2) == 0 ? a.y : b.y, (i & 4) == 0 ? a.z : b.z));
    }
    return points;
  }

  static void check(String id, Gesture g) throws IOException {
    var rig = model(id);
    var points = new ArrayList<List<Vector3f>>();
    points.add(corners(rig));
    int max =
        switch (g) {
          case THRUST -> 3;
          case REEL, READ -> 7;
          case STRIKE -> 2;
          default -> 0;
        };
    for (int i = 1; i <= max; i++)
      points.add(g == Gesture.STRIKE ? points.get(0) : corners(model(id + "_" + i)));
    float far = 0, rest = 0, near = 10, worst = 0;
    Set<Integer> frames = new HashSet<>();
    for (int hand : new int[] {-1, 1}) {
      var display =
          rig.getAsJsonObject("display")
              .getAsJsonObject("firstperson_" + (hand == 1 ? "right" : "left") + "hand");
      var tr =
          new ItemTransform(
              vec(display, "rotation"), vec(display, "translation").div(16), vec(display, "scale"));
      var v = new Vector3f();
      Matrix4f start = null;
      float prev = -1;
      for (int i = 0; i <= 200; i++) {
        float t = GearMotion.timing(id, i / 200f);
        require(t > prev && t <= 1, id + " timing");
        prev = t;
        var pose = new PoseStack();
        float use = g == Gesture.REEL ? t * 16 : g == Gesture.READ ? GearMotion.inspection(t) : 0;
        int f = g == Gesture.REEL ? (int) (use / 2) % 8 : GearMotion.actionFrame(g, t);
        frames.add(f);
        if (!GearMotion.first(g, pose, hand, 0, t, use)) pose.translate(hand * .56f, -.52f, -.72f);
        tr.apply(hand == -1, pose);
        var m = pose.last().pose();
        require(m.isFinite() && pose.last().normal().isFinite(), id + " finite");
        if (i == 0) start = m;
        if (i == 200 && g != Gesture.REEL)
          require(start.equals(m, .00001f), id + " does not reset");
        for (var point : points.get(f)) {
          m.transformPosition(point, v);
          near = Math.min(near, -v.z);
          // The grip enters from the bottom. Only lateral cropping within the viewport matters.
          if (v.y < v.z * .7002075f) continue;
          float u = Math.abs(v.x) / (-v.z * .7002075f * 1440 / 920);
          if (i == 0) rest = Math.max(u, rest);
          if (u > far) {
            far = u;
            worst = t;
          }
        }
        var arm = new ModelPart(List.of(), Map.of());
        var other = new ModelPart(List.of(), Map.of());
        boolean changed = GearMotion.poseArm(g, arm, hand, t, .12f, use);
        require(changed == GearMotion.poseArm(g, other, -hand, t, .12f, use), id + " mismatch");
        require(
            arm.xRot == other.xRot
                && arm.z == other.z
                && arm.yRot == -other.yRot
                && arm.zRot == -other.zRot
                && Math.abs(arm.xRot) < 2.6
                && Math.abs(arm.yRot) < 1
                && Math.abs(arm.zRot) < 1,
            id + " third person");
      }
    }
    require(frames.size() == max + 1, id + " missing stages");
    System.out.printf(
        Locale.ROOT, "%s rest %.3f peak %.3f at %.2f minZ %.3f%n", id, rest, far, worst, near);
    require(near > .06f, id + " near plane");
    require(far < .98f, id + " crosses screen edge at " + worst);
  }

  public static void main(String[] args) throws IOException {
    for (var family : List.of("verdite", "rimeguard", "abyssal"))
      for (var e : TYPES.entrySet()) check(family + "_" + e.getKey(), e.getValue());
    check("rift_pike", Gesture.THRUST);
    check("seam_hammer", Gesture.STRIKE);
    check("depth_gauge", Gesture.READ);
    check("belay_reel", Gesture.REEL);
    System.out.println("PASS 19 held rigs, both arms, 201 samples per motion");
  }
}
