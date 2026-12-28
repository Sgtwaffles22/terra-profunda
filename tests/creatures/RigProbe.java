package descent.client;

import com.mojang.blaze3d.vertex.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Render the baked Minecraft quads to a vertex sink without opening a game window. */
public class RigProbe implements VertexConsumer {
  public record V(float x, float y, float z, float u, float v) {}

  final List<V> points = new ArrayList<>();
  private float x, y, z;

  public VertexConsumer addVertex(float x, float y, float z) {
    this.x = x * 16;
    this.y = y * 16;
    this.z = z * 16;
    return this;
  }

  public VertexConsumer setUv(float u, float v) {
    if (!Float.isFinite(x + y + z + u + v) || u < 0 || u > 1 || v < 0 || v > 1)
      throw new AssertionError("invalid vertex");
    points.add(new V(x, y, z, u, v));
    return this;
  }

  public VertexConsumer setColor(int r, int g, int b, int a) {
    return this;
  }

  public VertexConsumer setNormal(float x, float y, float z) {
    return this;
  }

  public VertexConsumer setUv1(int a, int b) {
    return this;
  }

  public VertexConsumer setUv2(int a, int b) {
    return this;
  }

  static final String[] IDS = {"frost_weaver", "ember_wisp", "lost_foreman", "cinder_king"};
  static final Path assets = Path.of("src/main/resources/assets/descent");

  static Rig load(String id) throws IOException {
    try (var in = Files.newBufferedReader(assets.resolve("rigs/" + id + ".json"))) {
      return new Rig(id, in);
    }
  }

  List<V> sample(Rig model, float t, float speed, float hit, float wave, boolean charge) {
    model.pose(t, t * .52f, speed, .1f, .05f, hit, wave, charge, speed * .5f);
    points.clear();
    model.root.render(new PoseStack(), this, 0, 0);
    return List.copyOf(points);
  }

  List<V> mesh(Rig rig) {
    points.clear();
    rig.root.render(new PoseStack(), this, 0, 0);
    return List.copyOf(points);
  }

  void lifts() throws IOException {
    var car = load("cabin");
    var drum = load("spindle");
    car.cabin(0, 0, false, false);
    var closed = mesh(car);
    car.cabin(1, 0, false, false);
    if (closed.equals(mesh(car))) throw new AssertionError("doors");
    car.cabin(0, 0, true, false);
    if (mesh(car).size() <= closed.size()) throw new AssertionError("shipment mesh");
    var stopped = mesh(drum);
    for (int i = 1; i <= 80; i++) {
      car.cabin(i / 80f, i * .25f, true, false);
      for (var v : mesh(car))
        if (v.y < -36 || v.y > 0 || Math.abs(v.x) > 8.01 || Math.abs(v.z) > 8.5)
          throw new AssertionError("shaft envelope " + v);
      drum.get("drum").yRot = i * .18f;
      var spun = mesh(drum);
      if (stopped.equals(spun)) throw new AssertionError("static spindle");
      for (var v : spun)
        if (Math.abs(v.x) > 8.01 || Math.abs(v.z) > 8.01 || v.y > .001 || v.y < -16.001)
          throw new AssertionError("winch envelope " + v);
    }
    car.cabin(0, 0, false, false);
    if (!closed.equals(mesh(car))) throw new AssertionError("lift pose leak");
    System.out.println("RIG animated doors, cargo, wheels and spindle passed");
  }

  public static void main(String[] args) throws Exception {
    var sink = new RigProbe();
    sink.lifts();
    WorkerGrip.verify();
    for (String id : List.of("cage3", "cage5", "passenger_motor", "freight_motor", "roadheader")) {
      var model = load(id);
      var still = sink.mesh(model);
      for (int n = 1; n < 81; n++) {
        if (id.startsWith("cage")) model.cage(n / 80f, false);
        else if (id.equals("roadheader")) model.get("disc").zRot = .15f * n;
        else model.motor(.08f * n);
        if (still.equals(sink.mesh(model))) throw new AssertionError(id + " static");
      }
      System.out.println("RIG " + id + " passed");
    }
    for (var part : List.of("cutter", "flywheel", "crown")) {
      var rig = load(part);
      var rest = sink.mesh(rig);
      for (int i = 1; i <= 80; i++) {
        rig.get("rotor").yRot = i * .145f;
        var frame = sink.mesh(rig);
        if (frame.equals(rest)) throw new AssertionError(part + " stationary");
        for (var v : frame)
          if (Math.abs(v.x) > 8.01 || Math.abs(v.z) > 8.01 || v.y > 0 || v.y < -16.01)
            throw new AssertionError(part + " envelope " + v);
      }
      System.out.println("RIG " + part + " 80 poses passed");
    }
    for (String name : List.of("lantern_moth", "shale_grazer", "gloam_stalker")) {
      var rig = load(name);
      var rest = sink.sample(rig, 0, 0, 0, 0, false);
      for (int i = 1; i <= 80; i++)
        if (rest.equals(sink.sample(rig, i, .8f, .3f, 0, false))) throw new AssertionError(name);
      if (!rest.equals(sink.sample(rig, 0, 0, 0, 0, false))) throw new AssertionError("pose leak");
      System.out.println("RIG " + name + " 80 poses passed");
    }
    for (var job :
        List.of(
            "miner",
            "engineer",
            "machinist",
            "mining_foreman",
            "train_conductor",
            "station_master",
            "quartermaster",
            "construction_worker",
            "industrial_engineer",
            "railway_guard",
            "tunnel_crawler",
            "scrap_golem",
            "rail_stalker",
            "iron_colossus",
            "blacksmith",
            "cartographer",
            "settlement_guard",
            "deep_merchant",
            "hollowed",
            "ironbound_raider",
            "ashen_legion",
            "iron_sovereign")) {
      var rig = load(job);
      rig.market(0, 0, 0, 0, 0, 0, 0, -1, 3, 1);
      var idle = sink.mesh(rig);
      for (int n = 1; n <= 80; n++) {
        rig.market(
            n, n * .38f, .8f, .3f, .1f, (n % 15) / 15f, n % 22, n % 30, 3 - (n % 4), 1 + n % 3);
        if (sink.mesh(rig).equals(idle)) throw new AssertionError(job + " static");
      }
      rig.market(0, 0, 0, 0, 0, 0, 0, -1, 3, 1);
      if (!sink.mesh(rig).equals(idle)) throw new AssertionError(job + " leaked pose");
    }
    System.out.println("RIG all 22 settlement characters, 1760 animation samples");
    for (String id : IDS) {
      var rig = load(id);
      var idle = sink.sample(rig, 0, 0, 0, -1, false);
      if (idle.size() < 24 || idle.size() % 24 != 0) throw new AssertionError("empty mesh");
      var base = ImageIO.read(assets.resolve("textures/entity/" + id + ".png").toFile());
      var glow = ImageIO.read(assets.resolve("textures/entity/" + id + "_glow.png").toFile());
      int lit = 0;
      for (int i = 0; i < idle.size(); i += 4) {
        float u = 0, v = 0;
        for (int j = 0; j < 4; j++) {
          u += idle.get(i + j).u;
          v += idle.get(i + j).v;
        }
        int x = (int) (u * base.getWidth() / 4), y = (int) (v * base.getHeight() / 4);
        if (base.getRGB(x, y) >>> 24 == 0) throw new AssertionError("missing color " + id);
        if (glow.getRGB(x, y) >>> 24 != 0) lit++;
      }
      if (lit == 0 || lit == idle.size() / 4) throw new AssertionError("bad glow mask");
      if (id.equals("ember_wisp")) {
        if (idle.equals(sink.sample(rig, 0, 0, 0, -1, true))) throw new AssertionError("charge");
      } else {
        if (idle.equals(sink.sample(rig, 0, 0, .5f, -1, false))) throw new AssertionError("melee");
        double foot = idle.stream().mapToDouble(V::y).max().orElseThrow();
        if (Math.abs(foot - 24) > .05) throw new AssertionError("feet " + foot);
      }
      if (id.equals("lost_foreman") || id.equals("cinder_king")) {
        var raised = sink.sample(rig, 0, 0, 0, 15, false);
        var slam = sink.sample(rig, 0, 0, 0, 20, false);
        if (idle.equals(raised)
            || idle.equals(slam)
            || raised.equals(slam)
            || !idle.equals(sink.sample(rig, 0, 0, 0, 29, false)))
          throw new AssertionError("shockwave");
      }
      for (int i = 1; i <= 160; i++) {
        var pose = sink.sample(rig, i * .5f, .75f, (i % 20) / 20f, (i % 80) * .5f, i % 40 > 20);
        if (pose.size() != idle.size() || pose.equals(idle)) throw new AssertionError("pose " + i);
      }
      if (!idle.equals(sink.sample(rig, 0, 0, 0, -1, false)))
        throw new AssertionError("pose leaked");
      System.out.println(
          "RIG "
              + id
              + " cubes="
              + idle.size() / 24
              + " lit faces="
              + lit
              + " Y="
              + idle.stream().mapToDouble(V::y).summaryStatistics());
    }
  }
}
