package visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import descent.VerticalRender;
import descent.client.GearArmorModel;
import descent.client.GearMotion;
import descent.gear.Abilities;
import descent.gear.BelayReel;
import descent.gear.Equipment;
import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.*;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.armortrim.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.presets.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@Mod("descentvisual")
public final class Preview {
  private int stage;
  private int handTime;
  private int network;
  private volatile BlockPos anchor;
  private volatile boolean latched;
  private final java.util.Set<String> spin = new java.util.HashSet<>();
  private String capture = "";
  private static final String[] HANDS = {
    "rift_pike",
    "seam_hammer",
    "verdite_sword",
    "belay_reel",
    "depth_gauge",
    "abyssal_axe",
    "rimeguard_pickaxe",
    "verdite_shovel",
    "abyssal_hoe"
  };

  private int frames;

  public Preview(IEventBus bus) {
    NeoForge.EVENT_BUS.addListener(this::tick);
    NeoForge.EVENT_BUS.addListener(this::capture);
  }

  private void capture(net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) {
    if (!capture.isEmpty()) {
      save(capture);
      capture = "";
    }
  }

  private void tick(ClientTickEvent.Post e) {
    Minecraft mc = Minecraft.getInstance();
    if (mc.getOverlay() != null) return;
    if (stage == 0 && mc.screen instanceof TitleScreen) {
      System.out.println("GEARCLIENT title");
      check(mc);
      stage = 1;
      mc.setScreen(new Panel(this));
    } else if (stage == 2) {
      stage = 3;
      System.out.println("GEARCLIENT opening flat fixture");
      var info =
          new LevelSettings(
              "Rig check",
              GameType.CREATIVE,
              false,
              Difficulty.PEACEFUL,
              true,
              new GameRules(),
              WorldDataConfiguration.DEFAULT);
      mc.createWorldOpenFlows()
          .createFreshLevel(
              "Rig",
              info,
              new WorldOptions(42L, false, false),
              reg ->
                  reg.registryOrThrow(Registries.WORLD_PRESET)
                      .getOrThrow(WorldPresets.FLAT)
                      .createWorldDimensions(),
              new TitleScreen());
    } else if (stage == 3 && mc.player != null && mc.level != null && mc.player.tickCount > 5) {
      exercise(mc);
      stage = 4;
      frames = 0;
      System.out.println("GEARCLIENT in disposable flat world");
      mc.setScreen(new Panel(this));
    } else if (stage == 5) {
      mc.setScreen(null);
      stage = 6;
    } else if (stage == 6) {
      if (mc.player == null) return;
      int index = handTime / 18, k = handTime % 18;
      if (index >= HANDS.length * 2) {
        stage = 7;
        return;
      }
      String id = HANDS[index % HANDS.length];
      if (k == 0) {
        mc.player.setMainArm(index < HANDS.length ? HumanoidArm.RIGHT : HumanoidArm.LEFT);
        mc.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Equipment.item(id)));
        mc.player.setXRot(5);
        mc.player.setYRot(0);
        mc.player.setYHeadRot(0);
      }
      if (k == 10) capture = id + (index < HANDS.length ? "-right" : "-left");
      if (k == 11) {
        if (id.equals("depth_gauge")) mc.player.getCooldowns().addCooldown(Equipment.item(id), 40);
        else if (id.equals("belay_reel")) mc.player.startUsingItem(InteractionHand.MAIN_HAND);
        else mc.player.swing(InteractionHand.MAIN_HAND);
      }
      if (k >= 12 && k <= 15) {
        if (id.equals("belay_reel")) {
          if (!mc.player.isUsingItem()) mc.player.startUsingItem(InteractionHand.MAIN_HAND);
        } else
          mc.player.attackAnim = mc.player.oAttackAnim = id.equals("seam_hammer") ? .22f : .41f;
      }
      if (k == 16) mc.player.stopUsingItem();
      if (k == 13) capture = id + (index < HANDS.length ? "-right-hit" : "-left-hit");
      handTime++;
    } else if (stage >= 7 && stage < 12) {
      linked(mc);
    }
  }

  private void linked(Minecraft mc) {
    var player = mc.player;
    var server = mc.getSingleplayerServer();
    require(player != null && server != null, "integrated player");
    var id = player.getUUID();
    require(++network <= 320, "linked timeout at " + stage + " spin " + spin);
    if (stage == 7) {
      player.setMainArm(HumanoidArm.RIGHT);
      player.setXRot(0);
      player.setYRot(0);
      player.setYHeadRot(0);
      player.getPersistentData().remove(Abilities.VISUAL + Abilities.LAMP);
      server.execute(
          () -> {
            var sp = server.getPlayerList().getPlayer(id);
            int i = 0;
            for (var slot :
                new EquipmentSlot[] {
                  EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                })
              sp.setItemSlot(
                  slot, new ItemStack(Equipment.item("verdite_" + Equipment.PIECES.get(i++))));
            sp.setItemInHand(
                InteractionHand.MAIN_HAND, new ItemStack(Equipment.item("belay_reel")));
            var pos = BlockPos.containing(sp.getEyePosition()).south(5);
            sp.serverLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            sp.inventoryMenu.broadcastFullState();
            anchor = pos;
          });
      stage = 8;
    } else if (stage == 8
        && anchor != null
        && player.level().getBlockState(anchor).is(Blocks.STONE)
        && Abilities.fullSet(player) == Equipment.Family.VERDITE
        && player.getMainHandItem().is(Equipment.item("belay_reel"))) {
      PacketDistributor.sendToServer(new Abilities.Trigger());
      stage = 9;
      System.out.println("GEARCLIENT sent Lamplight trigger");
    } else if (stage == 9
        && player.hasEffect(MobEffects.NIGHT_VISION)
        && player.getPersistentData().getLong(Abilities.VISUAL + Abilities.LAMP)
            > player.level().getGameTime()) {
      mc.options.keyUse.setDown(true);
      require(
          mc.gameMode.useItem(player, InteractionHand.MAIN_HAND).consumesAction(), "client attach");
      System.out.println("GEARCLIENT received Lamplight and latched on " + anchor);
      stage = 10;
    } else if (stage == 10) {
      int t = player.getTicksUsingItem();
      if (t == 5)
        server.execute(
            () -> {
              var sp = server.getPlayerList().getPlayer(id);
              latched = BelayReel.line(sp) != null && BelayReel.line(sp).block.equals(anchor);
            });
      if (t >= 2) {
        require(
            BelayReel.line(player) != null && anchor.equals(BelayReel.line(player).block),
            "rope anchor");
        String frame = art(mc, player.getUseItem(), ItemDisplayContext.FIRST_PERSON_RIGHT_HAND);
        if (frame.contains("/action/")) spin.add(frame);
      }
      if (t == 13) capture = "tether";
      if (t >= 19 && latched) {
        require(spin.size() == 7, "spool " + spin);
        mc.options.keyUse.setDown(false);
        mc.gameMode.releaseUsingItem(player);
        stage = 11;
      }
    } else if (stage == 11) {
      require(BelayReel.line(player) == null && !player.isUsingItem(), "release");
      System.out.println(
          "GEARCLIENT integrated server trigger, Lamplight pulse, anchored tether, 7 spool phases"
              + " and release");
      System.out.println("GEARCLIENT PASS");
      mc.stop();
      stage = 12;
    }
  }

  static void require(boolean b, String s) {
    if (!b) throw new AssertionError(s);
  }

  static String art(Minecraft mc, ItemStack stack, ItemDisplayContext context) {
    var model = mc.getItemRenderer().getModel(stack, mc.level, mc.player, 0);
    return model
        .applyTransform(context, new PoseStack(), context.name().contains("LEFT"))
        .getQuads(null, null, RandomSource.create(1))
        .getFirst()
        .getSprite()
        .contents()
        .name()
        .getPath();
  }

  static void movingParts(Minecraft mc) {
    var player = mc.player;
    var renderer = mc.getItemRenderer();
    var oldArm = player.swingingArm;
    float old = player.attackAnim, prev = player.oAttackAnim;
    for (var id : new String[] {"rift_pike", "seam_hammer"})
      for (var hand : InteractionHand.values()) {
        var prior = player.getItemInHand(hand);
        var stack = new ItemStack(Equipment.item(id));
        player.setItemInHand(hand, stack);
        player.swingingArm = hand;
        var frames = new java.util.HashSet<Object>();
        player.attackAnim = player.oAttackAnim = 0;
        var normal = renderer.getModel(stack, mc.level, player, 0);
        for (int i = 0; i < 40; i++) {
          player.attackAnim = player.oAttackAnim = i / 40f;
          var live = renderer.getModel(stack, mc.level, player, 0);
          require(live != mc.getModelManager().getMissingModel(), "missing action model " + id);
          frames.add(live);
          require(
              renderer.getModel(stack.copy(), mc.level, player, 0) == normal,
              "inactive copy inherited action " + id);
          player.swingingArm =
              hand == InteractionHand.MAIN_HAND
                  ? InteractionHand.OFF_HAND
                  : InteractionHand.MAIN_HAND;
          require(
              renderer.getModel(stack, mc.level, player, 0) == normal,
              "action leaked to other hand " + id);
          player.swingingArm = hand;
        }
        require(
            frames.size() == (id.equals("rift_pike") ? 4 : 3),
            "action count " + id + " " + frames.size());
        VerticalRender.toggleGearMotion();
        player.attackAnim = player.oAttackAnim = id.equals("rift_pike") ? .4f : .65f;
        require(
            art(mc, stack, ItemDisplayContext.FIRST_PERSON_LEFT_HAND).equals("item/rest/" + id),
            "motion disabled " + id);
        VerticalRender.toggleGearMotion();
        player.setItemInHand(hand, prior);
      }
    player.swingingArm = oldArm;
    player.attackAnim = old;
    player.oAttackAnim = prev;
    System.out.println(
        "GEARCLIENT pike and hammer action stages, both hands and motion toggle passed");
  }

  static void exercise(Minecraft mc) {
    var player = mc.player;
    require(VerticalRender.gearMotion(), "gear motion must be enabled by default");
    for (boolean enabled : new boolean[] {true, false}) {
      require(VerticalRender.gearMotion() == enabled, "toggle");
      for (var name : Equipment.names()) {
        var stack = new ItemStack(Equipment.item(name));
        String expected = "item/" + (enabled ? "" : "rest/") + name;
        for (var view :
            new ItemDisplayContext[] {
              ItemDisplayContext.GUI,
              ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
              ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
              ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
              ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
              ItemDisplayContext.FIXED,
              ItemDisplayContext.GROUND
            }) {
          String sprite = art(mc, stack, view);
          require(
              sprite.equals(expected), "expected " + expected + " in " + view + ", got " + sprite);
        }
        require(
            !stack.getHoverName().getString().startsWith("item.descent."), "missing name " + name);
      }
      VerticalRender.toggleGearMotion();
    }
    // The same camera fixture can capture 3.8.1, before the moving heads were added.
    if (!net.neoforged.fml.ModList.get()
        .getModContainerById("descent")
        .orElseThrow()
        .getModInfo()
        .getVersion()
        .toString()
        .equals("3.8.1")) movingParts(mc);
    var gauge = new ItemStack(Equipment.item("depth_gauge"));
    player.getCooldowns().addCooldown(gauge.getItem(), 40);
    var frames = new java.util.HashSet<String>();
    for (int i = 0; i < 40; i++) {
      frames.add(art(mc, gauge, ItemDisplayContext.GUI));
      player.getCooldowns().tick();
    }
    require(frames.size() == 7, "gauge frames " + frames);
    require(art(mc, gauge, ItemDisplayContext.GUI).equals("item/depth_gauge"), "gauge reset");
    var old = player.containerMenu;
    try {
      var menu = new net.minecraft.world.inventory.SmithingMenu(99, player.getInventory());
      player.containerMenu = menu;
      menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
      menu.getSlot(1).set(new ItemStack(Equipment.item("rimeguard_boots")));
      menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
      var out = menu.getSlot(3).getItem();
      require(out.is(Items.NETHERITE_BOOTS), "smithing output " + out);
      var tip = out.getTooltipLines(Item.TooltipContext.of(mc.level), player, TooltipFlag.NORMAL);
      require(
          tip.stream().anyMatch(line -> line.getString().contains("Heat Shield")),
          "missing smithing warning");
    } finally {
      player.containerMenu = old;
    }
    System.out.println(
        "GEARCLIENT 42 animated and 42 reduced-motion models, 7 gauge phases, smithing warning");
  }

  static void poses(GearArmorModel model) {
    var slot = model.piece;
    boolean visor = model.style == GearArmorModel.Style.GHOSTGLASS;
    var part =
        switch (slot) {
          case HEAD -> model.head.getChild(visor ? "lens" : "light");
          case CHEST -> model.body.getChild("spark");
          case LEGS -> model.leftLeg.getChild("jewel");
          case FEET -> model.leftLeg.getChild("buckle");
          default -> throw new AssertionError("invalid rig slot");
        };
    model.animate(0, 0, false, false, false, 0, 0);
    float rest = part.xScale;
    model.animate(17, .7f, true, true, false, 11, 12);
    require(Math.abs(part.xScale - rest) > .0001f, "static rig " + slot + " " + model.style);
    if (model.style == GearArmorModel.Style.RIMEGUARD
        && (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST)) {
      model.animate(6, 0, true, false, true, 0, 0);
      require(!part.visible, "shield still bright " + slot);
    }
    model.animate(60, 1, false, false, false, 0, 0);
    require(part.visible && part.xScale == rest, "rig state leak " + model.style + " " + slot);
  }

  static void curves() {
    for (var kind : GearMotion.Gesture.values())
      for (int hand : new int[] {-1, 1})
        for (int i = 0; i <= 100; i++) {
          float t = i * .01f;
          var pose = new PoseStack();
          boolean changed = GearMotion.first(kind, pose, hand, .1f, t, t * 10);
          require(
              pose.last().pose().isFinite() && pose.last().normal().isFinite(),
              "invalid transform");
          if (i > 0) require(changed == (kind != GearMotion.Gesture.IDLE), "motion " + kind);
        }
    require(
        GearMotion.thrust(.4f) == 1
            && GearMotion.thrust(0) == 0
            && GearMotion.thrust(1) == 0
            && GearMotion.impact(.17f) < 0
            && GearMotion.impact(.7f) > .9f,
        "curve endpoints");
    System.out.println("GEARCLIENT arm curves, shield state, all wearable parts move and reset");
  }

  static void check(Minecraft mc) {
    var missing = mc.getModelManager().getMissingModel();
    int count = 0, q = 0;
    for (String n : Equipment.names()) {
      var stack = new ItemStack(Equipment.item(n));
      var model = mc.getItemRenderer().getModel(stack, null, null, 0);
      require(model != missing, "missing " + n);
      var gui = model.applyTransform(ItemDisplayContext.GUI, new PoseStack(), false);
      require(gui.getQuads(null, null, RandomSource.create(42)).size() == 1, "gui " + n);
      for (var view :
          new ItemDisplayContext[] {
            ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
            ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
            ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
            ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
            ItemDisplayContext.GROUND,
            ItemDisplayContext.FIXED
          }) {
        var pose = new PoseStack();
        var held = model.applyTransform(view, pose, view.name().contains("LEFT"));
        var quads = held.getQuads(null, null, RandomSource.create(42));
        require(quads.size() > 10 && pose.last().pose().isFinite(), "held " + n);
        for (var face : quads)
          require(
              !face.getSprite().contents().name().getPath().equals("missingno"), "texture " + n);
        q += quads.size();
      }
      if (stack.getItem() instanceof ArmorItem a) {
        var gear =
            IClientItemExtensions.of(stack)
                .getHumanoidArmorModel(null, stack, a.getEquipmentSlot(), null);
        require(gear instanceof GearArmorModel, "armor " + n);
        poses((GearArmorModel) gear);
      }
      count++;
    }
    var gestures = java.util.EnumSet.noneOf(GearMotion.Gesture.class);
    for (String name : HANDS) gestures.add(GearMotion.kind(new ItemStack(Equipment.item(name))));
    require(
        gestures.size() == 9 && !gestures.contains(GearMotion.Gesture.IDLE),
        "gesture coverage " + gestures);
    curves();
    for (String key : Equipment.RELICS) {
      var block = Equipment.cache(key);
      require(
          mc.getBlockRenderer().getBlockModel(block.defaultBlockState()) != missing,
          "cache " + key);
    }
    System.out.println(
        "GEARCLIENT "
            + count
            + " custom models, "
            + q
            + " held and ground quads, 13 rigs, 4 caches");
  }

  static void save(String name) {
    try (var img = Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget())) {
      img.writeToFile(Path.of(name + ".png"));
      System.out.println("GEARCLIENT saved " + name);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  static final class Panel extends Screen {
    final Preview probe;

    Panel(Preview p) {
      super(Component.literal("Test bench"));
      probe = p;
    }

    @Override
    public boolean isPauseScreen() {
      return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float alpha) {
      g.fill(0, 0, width, height, 0xff171d29);
      if (probe.stage == 1) {
        int n = 0, d = Math.min(width / 9, height / 5);
        for (String key : Equipment.names()) {
          int x = (width - 9 * d) / 2 + d * (n % 9), y = (height - 5 * d) / 2 + d * (n / 9);
          g.fill(x + 2, y + 2, x + d - 2, y + d - 2, 0xff273042);
          g.pose().pushPose();
          g.pose().translate(x + 4, y + 4, 0);
          float s = (d - 8) / 16f;
          g.pose().scale(s, s, 1);
          g.renderItem(new ItemStack(Equipment.item(key)), 0, 0);
          g.pose().popPose();
          n++;
        }
        if (++probe.frames == 4) {
          g.flush();
          save("icons");
          probe.stage = 2;
        }
      } else if (probe.stage == 4) {
        var player = minecraft.player;
        int phase = probe.frames / 4;
        if (phase >= 10) {
          // First draw the family plates, then a 19-piece overview at the same display angle.
          int section = phase - 10;
          if (section < 4) grips(g, section);
          else arsenal(g);
          if (++probe.frames % 4 == 0) {
            g.flush();
            save(
                section < 3
                    ? "weapons-" + Equipment.Family.values()[section].key
                    : section == 3 ? "instruments" : "arsenal");
            if (section == 4) probe.stage = 5;
          }
          return;
        }
        if (phase >= 8) {
          boolean alternate = phase == 9;
          caches(g, alternate);
          if (++probe.frames % 4 == 0) {
            g.flush();
            save(alternate ? "cache-angles" : "caches");
          }
          return;
        }
        boolean study = phase == 6 || phase == 7;
        boolean rear = phase == 7;
        int i = 0;
        for (var f : Equipment.Family.values()) {
          int j = 0;
          boolean relic = phase == 1 || phase == 3 || phase == 4;
          player.setMainArm(phase == 2 ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
          for (var slot :
              new EquipmentSlot[] {
                EquipmentSlot.HEAD,
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND
              }) {
            String id = f.key + "_" + Equipment.PIECES.get(j++);
            if (phase == 5 && slot == EquipmentSlot.MAINHAND) id = f.key + "_pickaxe";
            if (relic && slot == EquipmentSlot.MAINHAND)
              id = Equipment.RELICS.get(new int[] {0, 1, 3}[i]);
            if (relic && slot == EquipmentSlot.HEAD && i == 1) id = "ghostglass_visor";
            var stack = new ItemStack(Equipment.item(id));
            if (phase == 2) {
              var access = player.registryAccess();
              if (slot != EquipmentSlot.MAINHAND)
                stack.set(
                    DataComponents.TRIM,
                    new ArmorTrim(
                        access
                            .registryOrThrow(Registries.TRIM_MATERIAL)
                            .getHolderOrThrow(TrimMaterials.QUARTZ),
                        access
                            .registryOrThrow(Registries.TRIM_PATTERN)
                            .getHolderOrThrow(TrimPatterns.SENTRY)));
              stack.enchant(
                  access
                      .registryOrThrow(Registries.ENCHANTMENT)
                      .getHolderOrThrow(Enchantments.UNBREAKING),
                  3);
            }
            player.setItemSlot(
                slot, study && slot == EquipmentSlot.MAINHAND ? ItemStack.EMPTY : stack);
          }
          for (int q = 0; q <= 3; q++)
            player
                .getPersistentData()
                .putLong(
                    Abilities.VISUAL + q,
                    player.level().getGameTime()
                        + ((phase == 4 || (phase == 5 && q == i)) ? 11 : 0));
          int left = i * width / 3, right = (i + 1) * width / 3;
          int color = new int[] {0xff172d2f, 0xff222e48, 0xff302239}[i];
          int gem = new int[] {0xff79efaf, 0xff88eaff, 0xffe684ff}[i];
          g.fill(left + 4, 8, right - 4, height - 8, color);
          String name =
              (relic
                      ? new String[] {"Belay Reel", "Rift Pike + Visor", "Seam Hammer"}
                      : new String[] {"Verdite", "Rimeguard", "Abyssal"})
                  [i];
          int mid = (left + right) / 2;
          g.pose().pushPose();
          g.pose().translate(mid, 25, 0);
          g.pose().scale(1.5f, 1.5f, 1);
          g.drawCenteredString(minecraft.font, name, 0, 0, gem);
          g.pose().popPose();
          String label =
              (relic
                      ? new String[] {"32 blocks of line", "7 damage  /  +1 reach", "1,024 uses"}
                      : new String[] {
                        "17 armour  /  Lamplight",
                        "20 armour  /  Heat Shield",
                        "22 armour  /  Echo Guard"
                      })
                  [i];
          if (study) {
            // Use the same view for each family, with unobstructed chest and back fittings.
            label = rear ? "Rear three-quarter view" : "Full armour set";
            g.fill(mid - 15, 46, mid + 15, 47, gem);
          }
          g.drawCenteredString(minecraft.font, label, mid, height - 34, 0xffd6dee9);
          player.yBodyRot = phase == 3 ? 115 : phase == 2 ? 203 : relic ? 132 : 157;
          player.setYRot(phase == 3 ? 115 : relic ? 132 : 180);
          player.yHeadRot = player.yHeadRotO = phase == 3 ? 123 : relic ? 150 : 180;
          player.setXRot(-4);
          if (study) {
            player.yBodyRot = player.yBodyRotO = rear ? -37 : 165;
            player.setYRot(player.yBodyRot);
            player.yHeadRot = player.yHeadRotO = rear ? -46 : 174;
            player.setXRot(0);
          }
          player.attackAnim = player.oAttackAnim = phase == 3 ? .52f : 0;
          player.swingingArm = InteractionHand.MAIN_HAND;
          var tilt = new Quaternionf().rotateX(.09f);
          var transform = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
          InventoryScreen.renderEntityInInventory(
              g,
              mid
                  + (study
                      ? 0
                      : phase == 3
                          ? (i == 1 ? -70 : -34)
                          : phase == 2 ? -7 : relic ? (i == 1 ? -34 : -24) : 5),
              height * .51f,
              (phase == 3 ? (i == 1 ? .185f : .235f) : relic ? (i == 1 ? .24f : .285f) : .32f)
                  * height,
              new Vector3f(0, player.getBbHeight() / 2 + .02f, 0),
              transform,
              tilt,
              player);
          i++;
        }
        if (++probe.frames % 4 == 0) {
          g.flush();
          save(
              new String[] {
                    "suits",
                    "finds",
                    "trims",
                    "action",
                    "active",
                    "abilities",
                    "armour",
                    "armour-rear"
                  }
                  [phase]);
        }
      }
    }

    static final int[] TINT = {0xff79efaf, 0xff88eaff, 0xffe684ff, 0xffffce84};
    static final int[] PLATE = {0xff172d2f, 0xff222e48, 0xff302239, 0xff332a29};
    static final String[] HEADS = {"Verdite", "Rimeguard", "Abyssal", "Unique finds & tools"};
    static final String[] TYPES = {"Sword", "Pickaxe", "Axe", "Shovel", "Hoe"};
    static final String[] RARE = {"belay_reel", "rift_pike", "seam_hammer", "depth_gauge"};
    static final String[] RARE_NAMES = {"Belay Reel", "Rift Pike", "Seam Hammer", "Depth Gauge"};

    static String key(int section, int i) {
      return section == 3
          ? RARE[i]
          : Equipment.Family.values()[section].key + "_" + Equipment.PIECES.get(i + 4);
    }

    void heading(GuiGraphics g, String title, int accent) {
      g.pose().pushPose();
      g.pose().translate(width / 2, 16, 0);
      g.pose().scale(1.7f, 1.7f, 1);
      g.drawCenteredString(minecraft.font, title, 0, 0, accent);
      g.pose().popPose();
    }

    void grips(GuiGraphics g, int section) {
      boolean unique = section == 3;
      int n = unique ? 4 : 5;
      int inset = 9, span = width - 2 * inset;
      int accent = TINT[section];
      heading(g, HEADS[section], accent);
      var p = minecraft.player;
      for (int i = 0; i < n; i++) {
        int left = inset + i * span / n,
            right = inset + (i + 1) * span / n,
            mid = (left + right) / 2;
        int cw = right - left;
        String id = key(section, i);
        g.fill(left + 2, 43, right - 2, height - 36, PLATE[section]);
        g.drawCenteredString(
            minecraft.font, unique ? RARE_NAMES[i] : TYPES[i], mid, 55, 0xfff2f5fc);
        display(g, id, mid, height * .315f, Math.min(cw * .87f, height * .29f));
        int line = height * 51 / 100;
        g.fill(left + 9, line, right - 9, line + 1, 0x306b899f);
        g.fill(mid - 11, line, mid + 11, line + 1, accent);

        // The tools plate uses the right offhand of a left-handed wearer.
        // A real offhand stack exercises the arm selector and the sleeve copy.
        var hand = unique ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        p.setMainArm(unique ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
        p.setItemInHand(
            unique ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, ItemStack.EMPTY);
        p.setItemInHand(hand, new ItemStack(Equipment.item(id)));
        require(p.getItemInHand(hand).is(Equipment.item(id)), "wrong active grip " + id);
        int family = unique ? Math.min(i, 2) : section;
        String prefix = Equipment.Family.values()[family].key + "_";
        int j = 0;
        for (var slot :
            new EquipmentSlot[] {
              EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
            })
          p.setItemSlot(slot, new ItemStack(Equipment.item(prefix + Equipment.PIECES.get(j++))));
        p.yBodyRot = p.yBodyRotO = 114;
        p.setYRot(114);
        p.yHeadRot = p.yHeadRotO = 122;
        p.setXRot(unique ? 0 : 4);
        p.swingingArm = hand;
        p.attackAnim =
            p.oAttackAnim =
                unique
                    ? new float[] {0, .40f, .52f, .54f}[i]
                    : new float[] {.52f, .54f, .55f, .52f, .58f}[i];
        if (id.equals("belay_reel")) p.startUsingItem(hand);
        var tilt = new Quaternionf().rotateX(.065f);
        var transform = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        boolean pike = id.equals("rift_pike");
        float size = Math.min(height * .179f, cw * (pike ? .347f : .423f));
        float shift = cw * (pike ? .245f : unique && i == 2 ? .17f : .11f);
        InventoryScreen.renderEntityInInventory(
            g,
            mid - shift,
            height * .731f,
            size,
            new Vector3f(0, p.getBbHeight() / 2 + .02f, 0),
            transform,
            tilt,
            p);
        if (p.isUsingItem()) p.stopUsingItem();
      }
      p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
      p.setMainArm(HumanoidArm.RIGHT);
      p.swingingArm = InteractionHand.MAIN_HAND;
      p.attackAnim = p.oAttackAnim = 0;
      g.drawCenteredString(
          minecraft.font,
          unique ? "Offhand grips" : "Main hand grips",
          width / 2,
          height - 22,
          accent);
    }

    void arsenal(GuiGraphics g) {
      heading(g, "Weapons & tools", 0xffeef3ff);
      int inset = 9, label = 89;
      int span = width - inset * 2 - label;
      for (int r = 0; r < 4; r++) {
        int top = 43 + (height - 52) * r / 4, bottom = 43 + (height - 52) * (r + 1) / 4;
        int n = r == 3 ? 4 : 5;
        g.fill(inset, top, width - inset, bottom - 3, PLATE[r]);
        g.fill(inset, top, inset + 2, bottom - 3, TINT[r]);
        g.drawCenteredString(
            minecraft.font,
            r == 3 ? "Unique" : HEADS[r],
            inset + label / 2,
            (top + bottom) / 2 - 6,
            TINT[r]);
        for (int i = 0; i < n; i++) {
          int mid = inset + label + (2 * i + 1) * span / (2 * n);
          display(g, key(r, i), mid, (top + bottom) * .5f - 9, (bottom - top) * .81f);
          g.drawCenteredString(
              minecraft.font, r == 3 ? RARE_NAMES[i] : TYPES[i], mid, bottom - 17, 0xffdbe6f4);
        }
      }
    }

    void display(GuiGraphics g, String key, float x, float y, float scale) {
      // Use the actual baked model, keeping its FIXED projection and relief lighting.
      var poses = g.pose();
      poses.pushPose();
      poses.translate(x, y, 115);
      poses.scale(scale, -scale, scale);
      poses.mulPose(Axis.XP.rotationDegrees(12));
      poses.mulPose(Axis.YP.rotationDegrees(153));
      minecraft
          .getItemRenderer()
          .renderStatic(
              new ItemStack(Equipment.item(key)),
              ItemDisplayContext.FIXED,
              LightTexture.FULL_BRIGHT,
              OverlayTexture.NO_OVERLAY,
              poses,
              minecraft.renderBuffers().bufferSource(),
              minecraft.level,
              0);
      poses.popPose();
      g.flush();
    }

    void caches(GuiGraphics g, boolean alternate) {
      for (int i = 0; i < 4; i++) {
        int mid = width / 4 + (i % 2) * (width / 2), row = height / 4 + (i / 2) * (height / 2);
        int y0 = row - height / 4, y1 = row + height / 4;
        var key = Equipment.RELICS.get(i);
        int color = new int[] {0xff172d2f, 0xff222e48, 0xff232b3d, 0xff302239}[i];
        int title = new int[] {0xff79efaf, 0xff88eaff, 0xff98e5ff, 0xffe684ff}[i];
        int size = Math.min(width / 5, height / 4);
        g.fill(mid - width / 4 + 4, y0 + 4, mid + width / 4 - 4, y1 - 4, color);
        g.drawCenteredString(
            minecraft.font, Equipment.item(key).getDescription(), mid, y0 + 18, title);
        if (alternate) {
          int offset = width / 8;
          int scale = Math.min(size, (int) (width * .15f));
          g.fill(mid, y0 + 42, mid + 1, y1 - 40, 0x305e779b);
          cache(g, key, mid - offset, row - 7, scale, 10, -90);
          cache(g, key, mid + offset, row - 7, scale, 27, 150);
          g.drawCenteredString(minecraft.font, "Side", mid - offset, y1 - 25, 0xffd6dee9);
          g.drawCenteredString(minecraft.font, "Back", mid + offset, y1 - 25, 0xffd6dee9);
          continue;
        }
        var band = descent.Caches.Band.values()[i];
        g.drawCenteredString(
            minecraft.font, "Y " + band.high + "  to  " + band.low, mid, y1 - 25, 0xffd6dee9);
        cache(g, key, mid, row - 7, size, 29, -30);
      }
    }

    void cache(GuiGraphics g, String key, int x, int y, int size, int tilt, int turn) {
      var poses = g.pose();
      poses.pushPose();
      poses.translate(x, y, 120);
      poses.scale(size, -size, size);
      poses.mulPose(Axis.XP.rotationDegrees(tilt));
      poses.mulPose(Axis.YP.rotationDegrees(turn));
      poses.translate(-.5f, -.5f, -.5f);
      minecraft
          .getBlockRenderer()
          .renderSingleBlock(
              Equipment.cache(key).defaultBlockState(),
              poses,
              minecraft.renderBuffers().bufferSource(),
              LightTexture.FULL_BRIGHT,
              OverlayTexture.NO_OVERLAY);
      poses.popPose();
      g.flush();
    }
  }
}
