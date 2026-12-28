package descent.client;

import com.google.gson.Gson;
import java.io.Reader;
import java.util.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;

/** Native model parts. Cache the joints once per resource reload, never on the render loop. */
final class Rig {
  record Box(float[] origin, int[] size, int[] uv) {}

  record Bone(String name, String parent, float[] pivot, float[] angles, List<Box> boxes) {}

  record File(int size, List<Bone> parts) {}

  final ModelPart root;
  private final Map<String, ModelPart> parts = new HashMap<>();
  private final ModelPart[] joints;
  private final String id;
  private final ModelPart[] a = new ModelPart[8], b = new ModelPart[8];

  Rig(String id, Reader source) {
    this.id = id;
    File spec = new Gson().fromJson(source, File.class);
    MeshDefinition mesh = new MeshDefinition();
    Map<String, PartDefinition> nodes = new HashMap<>();
    nodes.put("", mesh.getRoot());
    for (var node : spec.parts) {
      var cubes = CubeListBuilder.create();
      for (var block : node.boxes) {
        float[] v = block.origin;
        int[] d = block.size, u = block.uv;
        if (u[0] < 0
            || u[1] < 0
            || u[0] + 2 * (d[0] + d[2]) > spec.size
            || u[1] + d[1] + d[2] > spec.size)
          throw new IllegalArgumentException("UV outside atlas: " + node.name);
        cubes.texOffs(u[0], u[1]).addBox(v[0], v[1], v[2], d[0], d[1], d[2]);
      }
      float[] p = node.pivot, r = node.angles;
      if (nodes.containsKey(node.name) || !nodes.containsKey(node.parent))
        throw new IllegalArgumentException(node.name);
      nodes.put(
          node.name,
          nodes
              .get(node.parent)
              .addOrReplaceChild(
                  node.name,
                  cubes,
                  PartPose.offsetAndRotation(p[0], p[1], p[2], r[0], r[1], r[2])));
    }
    root = mesh.getRoot().bake(spec.size, spec.size);
    parts.put("", root);
    for (var node : spec.parts) parts.put(node.name, get(node.parent).getChild(node.name));
    joints = parts.values().toArray(ModelPart[]::new);
    if (id.equals("tunnel_crawler")) for (int i = 0; i < 8; i++) a[i] = get("foot" + i);
    if (id.equals("cage3") || id.equals("cage5")) {
      a[0] = get("door-1");
      a[1] = get("door1");
    }
    if (id.equals("frost_weaver"))
      for (int i = 0; i < 8; i++) {
        String name = (i < 4 ? "r" : "l") + (i % 4);
        a[i] = get("hip" + name);
        b[i] = get("knee" + name);
      }
    if (id.equals("ember_wisp"))
      for (int i = 0; i < 4; i++) {
        a[i] = get("orbit" + i);
        b[i] = get("fin" + i);
        a[i + 4] = get("tail" + i);
      }
  }

  ModelPart get(String key) {
    return Objects.requireNonNull(parts.get(key), key);
  }

  private static float sin(float f) {
    return (float) Math.sin(f);
  }

  private static float cos(float f) {
    return (float) Math.cos(f);
  }

  private static float clamp(float f) {
    return Math.clamp(f, 0, 1);
  }

  private static float ease(float f) {
    f = clamp(f);
    return f * f * (3 - 2 * f);
  }

  // The wrench and hammer point along local -Y. Aim their heads up and forward
  // (-Z) after posing the arm, and seat the handle through the center of the glove.
  private void carryTool(float lift, float pitch) {
    var arm = get("armr");
    arm.xRot = -lift;
    arm.yRot = .52f;
    arm.zRot = .18f;
    var tool = get("tool");
    tool.setPos(0, 3.8f, -.5f);
    // Limit the back swing so the hammer handle cannot pass through the sleeve.
    tool.xRot = Math.min(1.97f, pitch - arm.xRot - get("handr").xRot);
    tool.yRot = .17f;
  }

  void market(
      float time,
      float stride,
      float speed,
      float yaw,
      float pitch,
      float swing,
      float greeting,
      float steam,
      int plates,
      int phase) {
    for (var j : joints) j.resetPose();
    float step = sin(stride * .67f) * clamp(speed);
    float breathe = sin(time * .12f),
        hit = sin(clamp(swing) * 3.14159f),
        nod = sin(greeting * .1428f);
    if (id.equals("tunnel_crawler")) {
      get("hull").y -= Math.abs(step) * 1.2f;
      get("jaw").xRot = .25f * breathe + .86f * hit;
      get("jaw").yRot = .5f * yaw;
      for (int i = 0; i < 8; i++) {
        var leg = a[i];
        float beat = sin(stride * .8f + (i / 2) * 1.7f + (i % 2) * 3.14f);
        leg.xRot = .52f * beat * speed;
        leg.zRot = (i % 2 == 0 ? 1 : -1) * (.08f + .17f * hit + .08f * breathe);
      }
      return;
    }
    var face = get("face");
    var body = get("body");
    var arm = get("armr");
    var off = get("arml");
    var tool = get("tool");
    var token = get("token");
    get("hips").y -= Math.abs(step) * .6f;
    get("legl").xRot = step * .69f;
    get("legr").xRot = -step * .69f;
    body.y += breathe * .18f;
    body.yRot = hit * .38f + step * .1f;
    face.xRot = pitch * .67f + nod * .27f;
    face.yRot = yaw * .8f;
    arm.xRot = .42f * step - .25f - hit * 1.26f;
    off.xRot = -.39f * step - .18f - nod * .8f;
    arm.zRot = .12f + breathe * .03f;
    off.zRot = -.12f - breathe * .03f;
    var cape = parts.get("cape");
    if (cape != null) cape.xRot += .33f * speed + .08f * breathe;
    tool.xRot = -arm.xRot * .7f - .76f * hit;
    switch (id) {
      case "miner", "hollowed" -> {
        token.xRot = -off.xRot + .23f + .3f * step;
        token.zRot = .18f * breathe;
        arm.xRot -= .38f * nod;
      }
      case "machinist" -> {
        get("ratchet").zRot = time * .16f;
        float turn = sin(time * .32f);
        carryTool(.78f + .1f * turn - .18f * step + .19f * hit, .69f - .1f * turn + .18f * hit);
        off.xRot = -.65f - .18f * step - .38f * nod;
        token.xRot = -off.xRot + .18f;
        token.z = -3.2f;
      }
      case "mining_foreman" -> {
        carryTool(
            .68f - .16f * step + .22f * nod + .14f * hit,
            .93f + .05f * breathe - .06f * nod + .07f * hit);
        off.xRot = -1.08f - .15f * step - .22f * nod;
        token.xRot = -off.xRot - .15f;
        token.z = -3.1f;
        face.xRot += .33f + .18f * breathe;
      }
      case "train_conductor" -> {
        off.xRot = -.9f - .9f * nod;
        token.xRot = -off.xRot + .18f;
        arm.xRot = -.9f + .08f * breathe;
        tool.xRot = .8f;
      }
      case "station_master" -> {
        off.xRot = -1f - .4f * sin(time * .19f);
        token.xRot = -off.xRot;
        arm.xRot = -.82f - .25f * nod;
        tool.xRot = .8f;
      }
      case "quartermaster" -> {
        off.xRot = -1.2f + .12f * step;
        token.xRot = 1.4f;
        arm.xRot = -.96f - .24f * nod;
        tool.xRot = 1;
        face.xRot += .2f;
      }
      case "construction_worker" -> {
        carryTool(.74f - .13f * step + .3f * hit, .92f + .2f * hit);
        off.xRot = -.78f + .12f * step;
        token.xRot = .5f;
      }
      case "industrial_engineer" -> {
        carryTool(.84f + .1f * breathe, .76f);
        off.xRot = -.86f - .3f * nod;
        token.zRot = .19f * time;
      }
      case "railway_guard" -> {
        carryTool(.7f + .37f * hit, .73f + .35f * hit);
        off.xRot = -.8f - .36f * hit;
        token.xRot = 1f;
      }
      case "scrap_golem" -> {
        body.zRot = .12f * step;
        arm.xRot -= .5f * hit;
        off.xRot -= 1.3f * hit;
        token.xRot += .25f * breathe;
      }
      case "rail_stalker" -> {
        body.xRot = .22f + .18f * speed;
        arm.xRot -= .9f;
        off.xRot -= .85f;
        token.zRot = .33f * hit;
      }
      case "engineer" -> {
        tool.zRot = .36f * sin(time * .19f) + nod;
        off.xRot -= .36f;
        arm.xRot -= .4f;
      }
      case "blacksmith" -> {
        arm.xRot -= .56f * (1 + sin(time * .27f));
        tool.xRot += .17f * breathe;
      }
      case "cartographer" -> {
        arm.xRot -= .67f + .38f * nod;
        tool.yRot = -.5f;
        face.xRot += .22f + .13f * breathe;
        tool.zRot = .08f * breathe;
      }
      case "settlement_guard", "ironbound_raider", "ashen_legion" -> {
        off.xRot -= .33f + hit * .4f;
        token.xRot = -off.xRot + .23f;
        arm.zRot += hit * .36f;
        tool.zRot += .18f * breathe;
      }
      case "deep_merchant" -> {
        token.xRot = -off.xRot + .23f;
        token.y += .55f * breathe;
        tool.zRot = .12f * breathe;
        arm.xRot -= .38f * nod;
      }
      case "iron_colossus", "iron_sovereign" -> {
        if (id.equals("iron_colossus")) get("turbine").zRot = time * (.07f + phase * .04f);
        float charge = ease(steam / 18) * (1 - ease((steam - 21) / 5));
        body.xRot = .13f + .24f * hit - .23f * charge;
        for (int i = 0; i < 3; i++)
          get(i == 0 ? "plate0" : i == 1 ? "plate1" : "plate2").visible = i < plates;
        arm.xRot -= charge * 1.8f;
        off.xRot -= charge * 1.8f;
        arm.zRot += charge * .61f;
        off.zRot -= charge * .61f;
        tool.xRot = 0;
        tool.yRot = time * (.16f + .16f * phase);
        token.yRot = -tool.yRot;
      }
    }
  }

  void motor(float travel) {
    get("axle10").xRot = travel;
    get("axle-11").xRot = travel;
  }

  void cage(float doors, boolean loaded) {
    get("pallets").visible = loaded;
    for (int s = -1; s <= 1; s += 2) {
      var door = a[(s + 1) / 2];
      door.x = s * 6.9f * ease(doors);
      door.xScale = 1 - .87f * ease(doors);
    }
  }

  void cabin(float doors, float height, boolean cargo, boolean wide) {
    for (var joint : joints) joint.resetPose();
    float slide = 6 * ease(doors);
    get("gateL").x -= slide;
    get("gateR").x += slide;
    get("gateL").xScale = get("gateR").xScale = 1 - .89f * ease(doors);
    get("cargo").visible = cargo;
    get("brake").y += .8f * ease(doors);
    get("wheelL").zRot = height * 3;
    get("wheelR").zRot = -height * 3;
    get("coupler").visible = wide;
  }

  void pose(
      float time,
      float stride,
      float speed,
      float yaw,
      float pitch,
      float swing,
      float wave,
      boolean charged,
      float dodge) {
    for (var joint : joints) joint.resetPose();
    speed = clamp(speed);
    float hit = sin(clamp(swing) * 3.141593f);
    switch (id) {
      case "lantern_moth" -> {
        get("body").y += sin(time * .21f) * .8f;
        get("head").yRot = yaw * .5f;
        float flap = sin(time * 1.24f) * .76f + .23f;
        get("wing0").zRot = flap;
        get("wing1").zRot = -flap;
      }
      case "shale_grazer", "gloam_stalker" -> {
        get("body").y += sin(time * .12f) * .17f + cos(stride * 1.5f) * speed * .38f;
        get("head").xRot = pitch * .6f + sin(time * .14f) * .12f + hit * .6f;
        get("head").yRot = yaw * .61f;
        get("body").z -= hit * 3;
        get("tail").yRot = sin(time * .19f) * .45f;
        float step = cos(stride * .75f) * speed * .79f;
        get("leg0").xRot = get("leg3").xRot = step;
        get("leg1").xRot = get("leg2").xRot = -step;
      }
      case "frost_weaver" -> weaver(time, stride, speed, yaw, pitch, hit);
      case "ember_wisp" -> wisp(time, yaw, pitch, charged, dodge);
      case "lost_foreman", "cinder_king" ->
          boss(time, stride, speed, yaw, pitch, swing, wave, id.equals("cinder_king"));
      default -> throw new IllegalArgumentException(id);
    }
  }

  private void weaver(float t, float stride, float speed, float yaw, float pitch, float hit) {
    var body = get("body");
    var head = get("head");
    float breath = sin(t * .12f);
    body.y += breath * .16f + speed * .32f * cos(stride * 1.6f);
    body.z -= hit * 1.85f;
    body.xRot -= hit * .15f;
    head.yRot = yaw * .62f;
    head.xRot = pitch * .55f + hit * .38f;
    get("sac").xRot += breath * .09f + hit * .2f;
    get("fangr").zRot += .25f * breath - .65f * hit;
    get("fangl").zRot -= .25f * breath - .65f * hit;
    // Alternate diagonal pairs. Raise a foot only during its forward stroke.
    for (int i = 0; i < 8; i++) {
      float s = i < 4 ? -1 : 1;
      float phase = stride * .81f + (i % 4) * 2.75f + (i >= 4 ? 3.141593f : 0);
      float lift = Math.max(0, cos(phase)) * speed;
      float strike = i % 4 == 0 ? hit : 0;
      a[i].yRot += s * (sin(phase) * speed * .4f + strike * .38f);
      a[i].zRot -= s * (lift * .33f + strike * .32f);
      b[i].zRot += s * (lift * .36f - strike * .25f);
    }
  }

  private void wisp(float t, float yaw, float pitch, boolean charged, float dodge) {
    var core = get("core");
    float pulse = sin(t * .21f);
    core.y += 1.1f * pulse;
    core.zRot = .055f * sin(t * .13f);
    core.xRot = -.28f * dodge;
    get("mask").yRot = yaw * .5f;
    get("mask").xRot = pitch * .6f;
    get("flamel").yScale = 1 + .18f * sin(t * .49f);
    get("flamer").yScale = 1 + .19f * cos(t * .42f);
    for (int i = 0; i < 4; i++) {
      float phase = t * .17f + i * 1.570796f;
      a[i].yRot += t * .086f;
      a[i].y = sin(phase) * .65f + 4.7f * Math.max(0, sin(a[i].yRot));
      b[i].x += (charged ? 1.7f : 0) + .45f * cos(phase);
      b[i].zRot += (charged ? .55f : 0) + sin(phase) * .17f;
      var tail = a[i + 4];
      tail.zRot = .23f * sin(t * .24f - i * .72f);
      tail.xRot = .19f * cos(t * .18f - i * .5f) + .18f * dodge;
    }
  }

  private void boss(
      float t,
      float stride,
      float speed,
      float yaw,
      float pitch,
      float swing,
      float wave,
      boolean king) {
    float phase = stride * .65f, step = sin(phase) * speed, idle = sin(t * (king ? .085f : .12f));
    float reach = sin(clamp(swing) * 3.141593f);
    // The server starts a 20-tick warning. Hold the weapon aloft, strike and recover.
    float raise = ease(wave / 13) * (1 - ease((wave - 17) / 4));
    float slam = ease((wave - 17) / 3) * (1 - ease((wave - 20) / 8));
    float power = raise + slam;
    var hips = get("hips");
    var chest = get("chest");
    var head = get("head");
    hips.y -= Math.abs(step) * .62f;
    hips.y += slam * 1.25f;
    chest.y += idle * .21f;
    chest.xRot = (king ? 0 : .1f) + .04f * idle + .28f * slam - .2f * raise;
    chest.yRot = .1f * step + .36f * reach;
    head.xRot = pitch * .8f - chest.xRot * .65f;
    head.yRot = yaw * .8f;
    get("legr").xRot = .63f * step - .15f * slam;
    get("legl").xRot = -.63f * step - .15f * slam;
    get("bootr").xRot = .52f * Math.max(0, cos(phase)) * speed + .38f * slam;
    get("bootl").xRot = .52f * Math.max(0, -cos(phase)) * speed + .38f * slam;
    var right = get("armr");
    var left = get("arml");
    right.xRot = -.35f * step - .23f - 1.43f * reach * (1 - power) - 1.89f * raise - .92f * slam;
    left.xRot = .42f * step - .15f - .85f * raise + .24f * slam;
    right.zRot = .14f + .04f * idle + .64f * raise;
    left.zRot = -.14f - .04f * idle - (king ? 1.12f : .42f) * raise;
    get("handr").xRot -= .12f * idle + .22f * reach;
    get("weapon").xRot += (king ? .29f : .14f) + (king ? 1.4f : 1.8f) * slam + .25f * reach;
    get("weapon").yRot = .33f - .6f * reach;
    if (king) {
      get("heart").xScale = get("heart").yScale = 1 + .08f * sin(t * .25f) + .22f * raise;
      get("crown").y -= .28f + .26f * idle + .65f * raise;
      get("capel").xRot += speed * .29f + .08f * idle + .27f * slam;
      get("caper").xRot += speed * .29f - .08f * idle + .27f * slam;
      get("heml").xRot = .21f * sin(t * .14f) + .13f * step;
      get("hemr").xRot = .21f * sin(t * .14f - .6f) - .13f * step;
    } else {
      var lantern = get("lantern");
      lantern.xRot =
          -left.xRot - get("handl").xRot - chest.xRot + .24f * speed * cos(phase) + .12f * idle;
      lantern.zRot = -left.zRot + .13f * idle;
    }
  }
}
