package descent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.EquipmentSlot;
import org.joml.Vector3f;

/**
 * Test the actual baked cuboids on the moving model. Each fitting has to join the corresponding
 * wearable surface through its own part of the model.
 */
public final class ArmourProbe {
  private static int checked;
  private static final Set<String> detached = new TreeSet<>();

  private record Box(String name, List<Vector3f> vertices, List<Vector3f> axes)
      implements VertexConsumer {
    Box(String name) {
      this(name, new ArrayList<>(), new ArrayList<>());
    }

    public VertexConsumer addVertex(float x, float y, float z) {
      vertices.add(new Vector3f(x * 16, y * 16, z * 16));
      return this;
    }

    public VertexConsumer setColor(int r, int g, int b, int a) {
      return this;
    }

    public VertexConsumer setUv(float u, float v) {
      return this;
    }

    public VertexConsumer setUv1(int x, int y) {
      return this;
    }

    public VertexConsumer setUv2(int x, int y) {
      return this;
    }

    public VertexConsumer setNormal(float x, float y, float z) {
      return this;
    }

    void finish() {
      if (vertices.size() != 24) throw new AssertionError("Not a cuboid " + vertices.size());
      for (int i = 0; i < 24; i += 4) {
        var a = vertices.get(i);
        var u = new Vector3f(vertices.get(i + 1)).sub(a);
        var v = new Vector3f(vertices.get(i + 3)).sub(a);
        Vector3f n = u.cross(v).normalize();
        if (!n.isFinite()) throw new AssertionError(name);
        if (axes.stream().noneMatch(t -> Math.abs(t.dot(n)) > .99999)) axes.add(n);
      }
      if (axes.size() != 3) throw new AssertionError("bad axes " + name);
    }

    boolean separate(Box b, Vector3f ax) {
      float l = Float.MAX_VALUE, h = -Float.MAX_VALUE, m = l, n = h;
      for (Vector3f v : vertices) {
        float d = ax.dot(v);
        l = Math.min(l, d);
        h = Math.max(h, d);
      }
      for (Vector3f v : b.vertices) {
        float d = ax.dot(v);
        m = Math.min(m, d);
        n = Math.max(n, d);
      }
      return Math.min(h, n) + .0001f < Math.max(l, m);
    }

    boolean joins(Box b) {
      for (Vector3f x : axes) if (separate(b, x)) return false;
      for (Vector3f y : b.axes) if (separate(b, y)) return false;
      for (Vector3f x : axes)
        for (Vector3f y : b.axes) {
          Vector3f n = new Vector3f(x).cross(y);
          if (n.lengthSquared() > 1e-7f && separate(b, n.normalize())) return false;
        }
      return true;
    }
  }

  private static void test(GearArmorModel model, ModelPart part) {
    var boxes = new ArrayList<Box>();
    part.visit(
        new PoseStack(),
        (pose, path, id, cube) -> {
          ModelPart p = part;
          for (var segment : path.split("/"))
            if (!segment.isEmpty()) {
              p = p.getChild(segment);
              if (!p.visible) return;
            }
          var data = new Box(path);
          cube.compile(pose, data, 0, 0, -1);
          data.finish();
          boxes.add(data);
        });
    if (boxes.size() < 2 || !boxes.get(0).name.isEmpty()) throw new AssertionError("empty bone");
    checked++;
    var queue = new ArrayDeque<Box>();
    queue.add(boxes.remove(0));
    while (!queue.isEmpty()) {
      var a = queue.remove();
      for (var it = boxes.iterator(); it.hasNext(); ) {
        var b = it.next();
        if (a.joins(b)) {
          it.remove();
          queue.add(b);
        }
      }
    }
    for (var box : boxes) detached.add(model.style + " " + model.piece + box.name);
  }

  public static void main(String[] args) {
    int items = 0;
    for (var style : GearArmorModel.Style.values())
      for (var slot :
          List.of(
              EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
        if (style == GearArmorModel.Style.GHOSTGLASS && slot != EquipmentSlot.HEAD) continue;
        var m = GearArmorModel.make(style, slot);
        items++;
        for (int i = 0; i <= 24; i++) {
          float a = (float) (Math.sin(i * Math.PI / 12) * 1.7);
          m.leftArm.xRot = m.rightLeg.xRot = a;
          m.rightArm.xRot = m.leftLeg.xRot = -a;
          m.animate(4 * i, 1, i != 0, i >= 12, i > 15, Math.max(0, 22 - i), 24 - i);
          switch (slot) {
            case HEAD -> test(m, m.head);
            case CHEST -> {
              test(m, m.body);
              test(m, m.leftArm);
              test(m, m.rightArm);
            }
            default -> {
              test(m, m.leftLeg);
              test(m, m.rightLeg);
            }
          }
        }
      }
    if (!detached.isEmpty()) throw new AssertionError("Detached geometry " + detached);
    System.out.println("PASS " + items + " wearables, " + checked + " animated body-part checks");
  }
}
