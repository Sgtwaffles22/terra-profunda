package descent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Test the baked model in body space, including the full hand and shoulder transforms. */
final class WorkerGrip {
  record Box(String name, Vector3f center, Vector3f x, Vector3f y, Vector3f z, Vector3f half) {
    static Box of(String name, Matrix4f m, ModelPart.Cube c) {
      var low = new Vector3f(c.minX, c.minY, c.minZ);
      var high = new Vector3f(c.maxX, c.maxY, c.maxZ);
      var mid = new Vector3f(low).add(high).mul(1f / 32);
      return new Box(
          name,
          m.transformPosition(mid).mul(16),
          m.transformDirection(new Vector3f(1, 0, 0)),
          m.transformDirection(new Vector3f(0, 1, 0)),
          m.transformDirection(new Vector3f(0, 0, 1)),
          high.sub(low).mul(.5f));
    }

    float radius(Vector3f axis) {
      return Math.abs(x.dot(axis)) * half.x
          + Math.abs(y.dot(axis)) * half.y
          + Math.abs(z.dot(axis)) * half.z;
    }

    // Separating axes for the two posed cuboids, including their edge cross products.
    boolean touches(Box b) {
      var delta = new Vector3f(center).sub(b.center);
      var cross = new Vector3f();
      for (var a : List.of(x, y, z, b.x, b.y, b.z))
        if (Math.abs(delta.dot(a)) >= radius(a) + b.radius(a)) return false;
      for (var a : List.of(x, y, z))
        for (var edge : List.of(b.x, b.y, b.z)) {
          a.cross(edge, cross);
          if (cross.lengthSquared() > 1e-8f
              && Math.abs(delta.dot(cross)) >= radius(cross) + b.radius(cross)) return false;
        }
      return true;
    }
  }

  static void sample(String name, Rig rig, int frame) {
    List<Box> tool = new ArrayList<>(), rest = new ArrayList<>();
    rig.root.visit(
        new PoseStack(),
        (pose, path, i, cube) -> {
          var part = path.substring(path.lastIndexOf('/') + 1);
          // The handle belongs inside the gripping glove.
          if (part.equals("handr")) return;
          (part.equals("tool") ? tool : rest).add(Box.of(part + i, pose.pose(), cube));
        });
    var grip = rig.get("tool");
    if (new Vector3f(grip.x, grip.y, grip.z).distance(0, 4, 0) > 1)
      throw new AssertionError(name + " loose grip");
    var axis = tool.getFirst().y;
    if (!(axis.z > .25f && axis.y > .25f))
      throw new AssertionError(name + " backwards handle " + frame + " " + axis);
    for (var box : tool)
      for (var body : rest)
        if (box.touches(body))
          throw new AssertionError(
              name + " frame " + frame + " " + box.name + " intersects " + body.name);
  }

  static void verify() throws Exception {
    for (String name : List.of("machinist", "mining_foreman")) {
      var rig = RigProbe.load(name);
      for (int i = 0; i < 3000; i++) {
        float stride = i * .42f;
        float speed = i < 80 ? 0 : 1;
        float swing = i >= 1800 ? (i % 20) / 20f : 0;
        float greeting = i >= 160 ? i % 23 : 0;
        rig.market(
            i,
            stride,
            speed,
            (float) Math.sin(i * .07) * 1.35f,
            (float) Math.sin(i * .11) * .9f,
            swing,
            greeting,
            -1,
            0,
            0);
        sample(name, rig, i);
      }
      System.out.println("RIG " + name + " 3000 grip, angle and clearance checks passed");
    }
  }
}
