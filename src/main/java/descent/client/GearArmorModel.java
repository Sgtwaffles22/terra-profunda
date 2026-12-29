package descent.client;

import descent.gear.Abilities;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.world.entity.*;

/**
 * Wearable platework. Standard panels share Minecraft's trim layout. The spare hat region supplies
 * the deformed 2-unit boxes for fittings, which move with their parent bones.
 */
public final class GearArmorModel extends HumanoidArmorModel<LivingEntity> {
  public enum Style {
    VERDITE,
    RIMEGUARD,
    ABYSSAL,
    GHOSTGLASS
  }

  private static final int DARK = 0,
      METAL = 1,
      BEVEL = 2,
      RIM = 3,
      GOLD = 4,
      GLASS = 5,
      SHADE = 6,
      LIT = 7,
      BLACK = 8,
      WHITE = 9;
  public final Style style;
  public final EquipmentSlot piece;
  public final ModelPart root;

  private GearArmorModel(ModelPart root, Style style, EquipmentSlot piece) {
    super(root);
    this.style = style;
    this.piece = piece;
    this.root = root;
  }

  private static PartDefinition box(
      PartDefinition part,
      String name,
      int tex,
      float x,
      float y,
      float z,
      float w,
      float h,
      float d) {
    return box(part, name, tex, x, y, z, w, h, d, 0);
  }

  private static PartDefinition box(
      PartDefinition part,
      String name,
      int tex,
      float x,
      float y,
      float z,
      float w,
      float h,
      float d,
      float tilt) {
    var cube =
        CubeListBuilder.create()
            .texOffs(32 + 8 * (tex % 4), 4 * (tex / 4))
            .addBox(-1, -1, -1, 2, 2, 2, new CubeDeformation(w / 2 - 1, h / 2 - 1, d / 2 - 1));
    return part.addOrReplaceChild(name, cube, PartPose.offsetAndRotation(x, y, z, 0, 0, tilt));
  }

  private static final int TANNED = 10,
      LEATHER = 11,
      PANEL = 12,
      GRILLE = 13,
      FACET = 14,
      RUNE = 15;
  private static final float DIAMOND = .7853982f;
  private static final int[] SIDES = {-1, 1};

  public static GearArmorModel make(Style style, EquipmentSlot slot) {
    var mesh =
        HumanoidArmorModel.createBodyLayer(
            new CubeDeformation(
                slot == EquipmentSlot.LEGS ? .48f : style == Style.GHOSTGLASS ? .51f : .97f));
    var root = mesh.getRoot();
    // Keep the usual trim UVs. The second skin area is reserved for small fittings.
    root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
    switch (slot) {
      case HEAD -> {
        if (style == Style.GHOSTGLASS) visor(root.getChild("head"));
        else helmet(root.getChild("head"), style);
      }
      case CHEST -> harness(root, style);
      case LEGS, FEET -> {
        for (int s : SIDES) {
          var leg = root.getChild(s < 0 ? "right_leg" : "left_leg");
          if (slot == EquipmentSlot.LEGS) greave(leg, style, s);
          else boot(leg, style, s);
        }
      }
      default -> throw new IllegalArgumentException("Unsupported equipment slot " + slot);
    }
    return new GearArmorModel(LayerDefinition.create(mesh, 64, 32).bakeRoot(), style, slot);
  }

  private static void visor(PartDefinition head) {
    box(head, "bridge", DARK, 0, -4.35f, -4.56f, 9.03f, 2.04f, .55f);
    box(head, "shade", RIM, -2.24f, -4.18f, -4.94f, 4.36f, 1.65f, .38f);
    box(head, "leftglass", GLASS, -2.23f, -4.04f, -5.15f, 3.88f, .91f, .21f);
    box(head, "reflection", LIT, -3.07f, -4.29f, -5.31f, 1.74f, .19f, .13f);
    box(head, "ring", RIM, 2.01f, -3.97f, -4.97f, 3.41f, 3.41f, 1.07f, DIAMOND);
    box(head, "housing", PANEL, 2.01f, -3.97f, -5.42f, 3.85f, 3.86f, .81f);
    box(head, "shutter", BLACK, 2.01f, -3.97f, -5.71f, 3.18f, 3.18f, .55f);
    box(head, "lens", GLASS, 2.01f, -3.97f, -6.01f, 2.65f, 2.65f, .43f);
    box(head, "glint", LIT, 1.54f, -4.5f, -6.29f, .73f, .66f, .15f);
    for (int s : SIDES) {
      box(head, "hinge" + s, GRILLE, s * 4.61f, -4.32f, -1.69f, .84f, 2.13f, 3.62f);
      box(head, "button" + s, GLASS, s * 5.02f, -4.32f, -1.69f, .19f, .78f, 1.15f);
    }
    box(head, "clip", BEVEL, 0, -4.29f, 4.58f, 2.25f, 2.05f, .57f);
    box(head, "clipinset", RIM, 0, -4.29f, 4.88f, 1.04f, 1.4f, .13f);
  }

  private static void helmet(PartDefinition h, Style style) {
    boolean green = style == Style.VERDITE, ice = style == Style.RIMEGUARD;
    for (int s : SIDES) {
      box(h, "side" + s, GRILLE, 4.95f * s, -3.46f, -.58f, .95f, 3.44f, 4.6f);
      box(
          h,
          "guard" + s,
          green ? PANEL : ice ? BEVEL : METAL,
          s * 4.35f,
          -3.04f,
          -4.39f,
          1.37f,
          green ? 3.76f : 4.38f,
          1.96f,
          s * (green ? 0 : .136f));
      box(
          h,
          "cheek" + s,
          green ? RIM : ice ? WHITE : GOLD,
          s * 4.03f,
          -2.02f,
          -5.41f,
          green ? 1.37f : .42f,
          green ? .63f : 2.85f,
          .24f,
          green ? 0 : s * .18f);
      if (green) {
        box(h, "stud" + s, GOLD, 4.55f * s, -3.3f, -5.42f, .52f, .62f, .19f);
        box(h, "rail" + s, RIM, s * 4.84f, -5.23f, .43f, .86f, .74f, 9.18f);
        box(h, "hinge" + s, GOLD, s * 5.45f, -3.89f, -2.1f, .21f, 1.27f, 1.29f);
      } else {
        box(
            h,
            "brow" + s,
            ice ? WHITE : GOLD,
            s * 2.92f,
            -5.54f,
            -5.11f,
            4.57f,
            .72f,
            .57f,
            -s * (ice ? .35f : .26f));
        box(
            h,
            "strip" + s,
            ice ? GLASS : SHADE,
            s * 3.14f,
            -5.07f,
            -5.4f,
            3.56f,
            .37f,
            .21f,
            -s * (ice ? .35f : .26f));
        if (ice) {
          box(h, "fin" + s, BEVEL, s * 4.93f, -7.56f, -1.43f, 1.24f, 5.07f, 3.83f, s * .77f);
          box(h, "ridge" + s, WHITE, s * 5.31f, -8.11f, -3.37f, .64f, 4.29f, .4f, s * .77f);
          box(h, "blade" + s, GLASS, s * 5.71f, -7.77f, -1.46f, .48f, 2.57f, 3.76f, s * .77f);
          box(h, "fan" + s, BEVEL, s * 4.94f, -6.42f, 1.92f, .97f, 3.98f, 2.85f, s * .68f);
          box(h, "nape" + s, RIM, s * 2.37f, -4.52f, 5.07f, 5.05f, .79f, .57f, -s * .28f);
        } else {
          box(h, "prong" + s, METAL, s * 4.46f, -7.83f, -3.17f, 1.85f, 5.34f, 2.98f, s * .33f);
          box(h, "crest" + s, FACET, s * 4.91f, -9.13f, -4.67f, 1.47f, 3.97f, .46f, s * .33f);
          box(h, "edging" + s, GOLD, s * 5.23f, -8.91f, -4.93f, .39f, 4.66f, .33f, s * .33f);
          box(h, "tip" + s, RIM, s * 5.49f, -10.77f, -3.41f, .87f, 1.89f, 2.52f, s * .21f);
          box(h, "arc" + s, RIM, s * 2.43f, -7.66f, -5.03f, 5.34f, .65f, .52f, s * .35f);
          box(h, "crown" + s, RIM, s * 4.97f, -6.39f, .43f, .58f, .63f, 9.06f);
          box(h, "nape" + s, GOLD, s * 2.46f, -5.28f, 5.08f, 5.14f, .62f, .46f, -s * .31f);
        }
      }
    }
    if (green) {
      // Low hardhat brim with a stepped profile, protecting the work lamp.
      box(h, "cap", METAL, 0, -8.99f, .03f, 7.65f, .74f, 8.26f);
      box(h, "strap", RIM, 0, -9.22f, 0, 1.92f, .67f, 9.86f);
      box(h, "brim", RIM, 0, -5.04f, -4.67f, 11.25f, .67f, 3.2f);
      box(h, "lip", GOLD, 0, -4.91f, -6.31f, 8.52f, .4f, .46f);
      box(h, "battery", PANEL, 0, -4.62f, 4.95f, 4.56f, 2.8f, 1.01f);
      box(h, "status", GLASS, 0, -4.52f, 5.51f, 2.17f, .46f, .15f);
    } else if (ice) {
      box(h, "spine", WHITE, 0, -8.94f, -.35f, 1.09f, .53f, 9.34f);
      box(h, "vent", GRILLE, 0, -3.52f, 5.09f, 2.98f, 3.52f, .51f);
    } else {
      box(h, "nose", METAL, 0, -3.79f, -5.11f, 1.09f, 3.92f, .62f);
      box(h, "noseedge", RIM, 0, -3.69f, -5.43f, .47f, 3.64f, .26f);
      box(h, "spine", RIM, 0, -9.02f, -.19f, 1.1f, .58f, 9.34f);
      box(h, "echo", RUNE, 0, -4.45f, 5.07f, 2.62f, 2.62f, .52f, DIAMOND);
    }
    float turn = green ? 0 : DIAMOND, y = green ? -6.58f : -6.32f;
    box(
        h,
        "mount",
        green || ice ? RIM : GOLD,
        0,
        y,
        -5.37f,
        green ? 3.7f : 3.21f,
        3.14f,
        .97f,
        turn);
    box(h, "baffle", ice ? DARK : BLACK, 0, y, -5.91f, green ? 3.11f : 2.57f, 2.56f, .42f, turn);
    box(h, "lamp", GLASS, 0, y, -6.18f, green ? 2.36f : 1.82f, 1.91f, .28f, turn);
    box(h, "light", LIT, 0, y, -6.38f, 1.14f, .93f, .19f, turn);
  }

  private static void harness(PartDefinition root, Style style) {
    var body = root.getChild("body");
    boolean green = style == Style.VERDITE, ice = style == Style.RIMEGUARD;
    float size = green ? 3.53f : ice ? 3.23f : 3.94f, turn = green ? 0 : DIAMOND;
    float y = green ? 4.24f : ice ? 4.73f : 4.12f;
    box(
        body,
        "rim",
        ice ? RIM : green ? RIM : GOLD,
        0,
        y,
        -3.05f,
        size,
        green ? 4.14f : size,
        .58f,
        turn);
    box(body, "setting", BLACK, 0, y, -3.38f, size - .54f, green ? 3.53f : size - .54f, .44f, turn);
    box(body, "core", GLASS, 0, y, -3.73f, size - 1.34f, green ? 2.8f : size - 1.34f, .58f, turn);
    box(body, "spark", LIT, 0, y, -4.07f, green ? .73f : .96f, green ? 1.78f : .96f, .18f, turn);
    box(body, "clasp", ice ? BEVEL : RIM, 0, 10.65f, -3.11f, green ? 2.95f : 2.35f, 1.52f, .61f);
    box(body, "inset", green ? LEATHER : ice ? GLASS : SHADE, 0, 10.6f, -3.46f, 1.51f, .66f, .21f);
    for (int s : SIDES) {
      var arm = root.getChild(s < 0 ? "right_arm" : "left_arm");
      if (green) {
        box(body, "link" + s, LEATHER, s * 2.99f, 2.94f, -3.11f, 1.54f, 6.71f, .48f, s * .16f);
        box(body, "buckle" + s, RIM, s * 3.15f, 2.03f, -3.42f, 1.93f, 1.01f, .41f, s * .16f);
        box(body, "stud" + s, GOLD, s * 2.71f, 4.68f, -3.38f, .5f, .57f, .25f);
        box(body, "pouch" + s, TANNED, s * 3.19f, 10.23f, -3.23f, 2.24f, 2.36f, 1.13f);
        box(body, "flap" + s, PANEL, s * 3.19f, 9.89f, -3.78f, 2.48f, 1.26f, .43f);
        box(body, "snap" + s, GOLD, s * 3.19f, 10.54f, -3.91f, .56f, .54f, .18f);
        // A belt-fed twin-cell power pack, nestling inside the shoulder width.
        box(body, "canister" + s, METAL, s * 2.79f, 4.33f, 3.44f, 1.59f, 6.1f, 1.65f);
        box(body, "hoop" + s, RIM, s * 2.79f, 2.05f, 3.44f, 1.81f, .81f, 1.91f);
        box(body, "hoopEnd" + s, RIM, s * 2.79f, 6.61f, 3.44f, 1.81f, .81f, 1.91f);
        box(arm, "cap", PANEL, s * 1.62f, -1.23f, 0, 5.35f, 3.94f, 6.37f, -s * .06f);
        box(arm, "edging", RIM, s * 1.69f, .53f, 0, 5.59f, .86f, 6.63f, -s * .06f);
        box(arm, "upper", METAL, s * 1.6f, -3.17f, 0, 4.2f, .72f, 5.51f);
        box(arm, "boss", GRILLE, s * 4.36f, -1.25f, 0, .55f, 2.72f, 4.83f, -s * .06f);
        box(arm, "brace", DARK, s * 1.08f, 2.04f, 0, 5.91f, 1.35f, 6.18f, -s * .042f);
        box(arm, "latch", GOLD, s * 2.79f, .43f, -3.34f, .69f, .71f, .21f);
        box(arm, "light", GLASS, s * 4.61f, -1.31f, 0, .2f, 1.02f, 1.72f);
      } else {
        float slant = ice ? .56f : .49f;
        box(
            body,
            "link" + s,
            ice ? WHITE : RIM,
            s * 3.01f,
            ice ? 3.04f : 2.56f,
            -3.15f,
            3.98f,
            ice ? 1.07f : .85f,
            .64f,
            -s * slant);
        box(
            body,
            "strip" + s,
            ice ? GLASS : SHADE,
            s * 3.33f,
            ice ? 4.26f : 3.82f,
            -3.27f,
            3.19f,
            .52f,
            .46f,
            -s * slant);
        box(
            body,
            "rib" + s,
            ice ? BEVEL : GOLD,
            s * 2.86f,
            6.38f,
            -3.1f,
            3.84f,
            .58f,
            .49f,
            -s * .41f);
        if (ice) {
          box(body, "chevron" + s, BEVEL, s * 2.04f, 4.69f, 3.17f, 5.41f, 1.14f, .83f, -s * .71f);
          box(body, "inner" + s, GLASS, s * 2.12f, 6.27f, 3.14f, 4.74f, .59f, .51f, -s * .65f);
          box(arm, "cap", BEVEL, s * 1.53f, -1.27f, 0, 5.47f, 3.99f, 6.31f, -s * .18f);
          box(arm, "edging", RIM, s * 1.41f, .42f, 0, 5.58f, .86f, 6.54f, -s * .18f);
          box(arm, "cascade", FACET, s * 1.51f, 1.74f, .03f, 5.46f, 1.94f, 6.21f, -s * .21f);
          box(arm, "blade", WHITE, s * 3.49f, -2.35f, .11f, 1.44f, 4.7f, 4.78f, s * .79f);
          box(arm, "barb", BEVEL, s * 4.04f, -1.36f, .62f, .88f, 3.8f, 3.84f, s * .89f);
          box(arm, "boss", RIM, s * 2.94f, -1.41f, -3.21f, 1.72f, 1.72f, .52f, DIAMOND);
          box(arm, "light", GLASS, s * 2.94f, -1.41f, -3.48f, 1.1f, 1.1f, .23f, DIAMOND);
        } else {
          box(body, "mantle" + s, FACET, s * 2.27f, 2.95f, 3.1f, 4.2f, 4.78f, .72f, -s * .29f);
          box(body, "gilt" + s, RIM, s * 2.35f, 5.36f, 3.31f, 4.47f, .51f, .49f, -s * .34f);
          box(arm, "cap", METAL, s * 1.66f, -1.39f, 0, 5.42f, 4.02f, 6.44f, -s * .16f);
          box(arm, "edging", GOLD, s * 1.77f, .36f, 0, 5.65f, .66f, 6.61f, -s * .16f);
          box(arm, "cascade", FACET, s * 1.62f, 1.26f, 0, 5.52f, 1.81f, 6.39f, -s * .16f);
          box(arm, "rim", RIM, s * 1.64f, 2.24f, 0, 5.55f, .5f, 6.45f, -s * .16f);
          box(arm, "blade", PANEL, s * 3.71f, -2.9f, .1f, 1.61f, 4.75f, 4.43f, s * .44f);
          box(arm, "barb", RIM, s * 2.06f, -3.29f, .11f, .92f, 2.54f, 3.45f, s * .39f);
          box(arm, "boss", RIM, s * 2.34f, -1.59f, -3.26f, 2.09f, 2.09f, .43f, DIAMOND);
          box(arm, "light", SHADE, s * 2.34f, -1.59f, -3.49f, 1.38f, 1.38f, .25f, DIAMOND);
        }
      }
    }
    if (green) {
      box(body, "pack", PANEL, 0, 4.75f, 3.79f, 4.06f, 7.52f, 1.9f);
      box(body, "grille", GRILLE, 0, 5.09f, 4.82f, 3.18f, 4.17f, .51f);
      box(body, "packLight", GLASS, 0, 2.23f, 4.78f, 2.11f, .58f, .31f);
    } else if (ice) {
      box(body, "keel", RIM, 0, 5.21f, 3.45f, 1.82f, 7.55f, .88f);
      box(body, "radiator", GRILLE, 0, 4.18f, 3.94f, 2.69f, 4.88f, .81f);
      box(body, "packLight", GLASS, 0, 7.81f, 3.9f, 1.35f, 1.35f, .35f, DIAMOND);
    } else {
      box(body, "keel", DARK, 0, 4.67f, 3.59f, 2.06f, 8.9f, 1.08f);
      box(body, "packLight", RUNE, 0, 3.81f, 4.18f, 3.31f, 3.31f, .74f, DIAMOND);
      box(body, "keeltip", RIM, 0, 7.88f, 4.17f, 1.41f, 1.41f, .33f, DIAMOND);
    }
  }

  private static void greave(PartDefinition leg, Style style, int s) {
    boolean green = style == Style.VERDITE, ice = style == Style.RIMEGUARD;
    float turn = green ? 0 : DIAMOND;
    box(
        leg,
        "thigh",
        green ? PANEL : ice ? BEVEL : FACET,
        s * 2.34f,
        2.76f,
        .15f,
        .85f,
        4.89f,
        4.47f,
        -s * .085f);
    if (green) {
      box(leg, "strap", LEATHER, s * .43f, 1.51f, .12f, 4.69f, .84f, 5.08f);
      box(leg, "clamp", RIM, s * 2.79f, 1.55f, .14f, .32f, 1.37f, 2.48f);
    } else if (ice) {
      box(leg, "taper", WHITE, s * 1.54f, 2.18f, -2.44f, 1.59f, 4.09f, .62f, s * .32f);
      box(leg, "edge", GLASS, s * 1.94f, 2.36f, -2.82f, .4f, 3.73f, .19f, s * .32f);
    } else {
      box(leg, "tasset", METAL, s * 1.33f, 2.17f, -2.38f, 1.92f, 4.33f, .66f, s * .17f);
      box(leg, "border", RIM, s * 2.12f, 2.18f, -2.75f, .43f, 4.59f, .37f, s * .17f);
      box(leg, "fin", GOLD, s * 2.78f, 2.24f, -.39f, .4f, 4.05f, .7f, -s * .14f);
    }
    box(
        leg,
        "knee",
        green ? METAL : ice ? BEVEL : DARK,
        s * .32f,
        5.29f,
        -2.59f,
        green ? 3.93f : 2.95f,
        green ? 2.92f : 2.95f,
        .81f,
        turn);
    box(
        leg,
        "band",
        RIM,
        s * .32f,
        5.29f,
        -3.09f,
        green ? 4.02f : 2.16f,
        green ? 1.01f : 2.16f,
        .33f,
        turn);
    box(leg, "jewel", GLASS, s * .32f, 5.29f, -3.29f, green ? 1.74f : 1.38f, 1.38f, .38f, turn);
  }

  private static void boot(PartDefinition leg, Style style, int s) {
    boolean green = style == Style.VERDITE, ice = style == Style.RIMEGUARD;
    box(
        leg,
        "cuff",
        ice ? BEVEL : RIM,
        s * .46f,
        7.78f,
        .03f,
        4.81f,
        .92f,
        6.09f,
        -s * (green ? 0 : .16f));
    box(
        leg,
        "toe",
        green ? PANEL : ice ? BEVEL : METAL,
        s * .38f,
        green ? 11.14f : 11.45f,
        -2.71f,
        4.51f,
        green ? 2.45f : 1.74f,
        2.13f);
    box(leg, "sole", green ? DARK : ice ? RIM : GOLD, s * .38f, 12.29f, -.65f, 4.67f, .57f, 6.53f);
    box(leg, "buckle", GLASS, s * 2.98f, 8.87f, -1.39f, .4f, 1.56f, 1.94f);
    if (green) {
      box(leg, "toeBand", RIM, s * .38f, 10.14f, -3.45f, 4.55f, .49f, .99f);
      box(leg, "tread", GRILLE, s * .38f, 11.67f, 2.94f, 4.11f, 1.79f, .54f);
    } else {
      box(leg, "toeEdge", ice ? WHITE : RIM, s * .38f, 10.73f, -3.56f, 4.55f, .38f, .66f);
      box(leg, "spur", ice ? WHITE : METAL, s * 2.71f, 7.66f, 1.13f, 1.02f, 3.36f, 1.72f, s * .38f);
      box(leg, "instep", ice ? WHITE : RIM, s * .45f, 9.43f, -3.07f, 1.93f, 1.93f, .62f, DIAMOND);
      box(leg, "tip", ice ? GLASS : SHADE, s * .45f, 9.43f, -3.43f, 1.23f, 1.23f, .32f, DIAMOND);
      box(leg, "heel", ice ? BEVEL : FACET, s * 1.02f, 9.73f, 2.94f, 2.78f, 3.45f, .54f, -s * .13f);
    }
  }

  private int left(LivingEntity entity, int effect) {
    if (!(entity instanceof net.minecraft.world.entity.player.Player)) return 0;
    return (int)
        Math.clamp(
            entity.getPersistentData().getLong(Abilities.VISUAL + effect)
                - entity.level().getGameTime(),
            0L,
            1800L);
  }

  public void update(LivingEntity entity, float age, float stride, boolean motion) {
    animate(
        age,
        stride,
        motion,
        left(entity, Abilities.LAMP) > 0,
        left(entity, Abilities.SHIELD) > 0,
        left(entity, Abilities.ECHO),
        left(entity, Abilities.VISOR));
  }

  private static float wave(float t) {
    return (float) Math.sin(t);
  }

  private static void scale(ModelPart p, float f) {
    p.xScale = f;
    p.yScale = f;
  }

  private static void shield(ModelPart p, boolean spent) {
    p.visible = !spent;
  }

  /** All transient transforms are assigned from the initial pose for each wearer. */
  public void animate(
      float age, float stride, boolean motion, boolean lit, boolean spent, int echo, int scan) {
    float sway = motion ? wave(age * .102f + style.ordinal()) : 0;
    float walk = motion ? Math.min(1, Math.abs(stride)) : 0;
    float pulse = motion && echo > 0 ? wave(Math.clamp(1 - echo / 22f, 0, 1) * (float) Math.PI) : 0;
    if (piece == EquipmentSlot.HEAD) {
      if (style == Style.GHOSTGLASS) {
        float t = motion && scan > 0 ? wave((1 - scan / 24f) * (float) Math.PI) : 0;
        var lens = head.getChild("lens");
        lens.z = lens.getInitialPose().z - .28f * t;
        var shutter = head.getChild("shutter");
        shutter.z = shutter.getInitialPose().z - .2f * t;
        var gleam = head.getChild("glint");
        gleam.x = gleam.getInitialPose().x + .25f * sway + .82f * t;
        gleam.z = gleam.getInitialPose().z - .28f * t;
        head.getChild("ring").zRot = .7854f + .48f * t;
        scale(lens, 1 + .1f * t);
      } else {
        boolean dark = style == Style.RIMEGUARD && spent;
        var light = head.getChild("light");
        float power = style == Style.VERDITE && lit ? .65f : pulse;
        scale(light, .84f + .14f * sway + power);
        light.visible = !dark;
        head.getChild("lamp").visible = !dark;
        if (style == Style.RIMEGUARD) {
          shield(head.getChild("strip1"), spent);
          shield(head.getChild("strip-1"), spent);
        }
      }
    } else if (piece == EquipmentSlot.CHEST) {
      boolean cold = style == Style.RIMEGUARD;
      var core = body.getChild("core");
      var spark = body.getChild("spark");
      core.visible = spark.visible = !(cold && spent);
      scale(core, 1 + .19f * pulse);
      scale(spark, .94f + .16f * sway + .97f * pulse);
      if (cold) {
        shield(body.getChild("strip1"), spent);
        shield(body.getChild("strip-1"), spent);
      }
      shield(body.getChild("packLight"), cold && spent);
      shield(leftArm.getChild("light"), cold && spent);
      shield(rightArm.getChild("light"), cold && spent);
      scale(body.getChild("packLight"), 1 + .07f * sway + .20f * pulse);
      shoulder(leftArm, walk, 1);
      shoulder(rightArm, walk, -1);
    } else {
      lower(leftLeg, walk, sway);
      lower(rightLeg, walk, sway);
    }
  }

  private void shoulder(ModelPart arm, float stride, float sign) {
    if (!arm.hasChild("blade")) {
      var p = arm.getChild("brace");
      p.y = p.getInitialPose().y - stride * .18f * Math.abs(arm.xRot);
      return;
    }
    var part = arm.getChild("blade");
    part.zRot = part.getInitialPose().zRot + sign * stride * .11f * Math.abs(arm.xRot);
  }

  private void lower(ModelPart leg, float stride, float sway) {
    boolean boots = piece == EquipmentSlot.FEET;
    float lift = stride * Math.max(0, -leg.xRot);
    if (boots) {
      var cuff = leg.getChild("cuff");
      cuff.y = cuff.getInitialPose().y - lift * .32f;
      scale(leg.getChild("buckle"), 1 + .09f * sway);
    } else {
      var k = leg.getChild("knee");
      var band = leg.getChild("band");
      var gem = leg.getChild("jewel");
      k.y = k.getInitialPose().y - .4f * lift;
      band.y = band.getInitialPose().y - .4f * lift;
      gem.y = gem.getInitialPose().y - .4f * lift;
      scale(gem, 1 + .085f * sway);
    }
  }
}
