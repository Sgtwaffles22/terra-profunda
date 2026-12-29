package descent.client;

import com.mojang.blaze3d.vertex.PoseStack;
import descent.VerticalRender;
import descent.gear.*;
import descent.gear.Instruments;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.*;
import net.minecraft.client.model.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.extensions.common.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client code is not referenced by the common item implementations. */
public final class GearClient implements IClientItemExtensions {
  private GearClient() {}

  private static KeyMapping use, reduce;
  private static final Map<Item, String> GEAR = new IdentityHashMap<>();
  private final Map<Item, GearArmorModel> armor = new IdentityHashMap<>();

  public static void register(IEventBus bus) {
    bus.addListener(GearClient::extensions);
    bus.addListener(GearClient::properties);
    bus.addListener(GearClient::keys);
    NeoForge.EVENT_BUS.addListener(GearClient::tick);
    NeoForge.EVENT_BUS.addListener(GearClient::tips);
    TetherRenderer.register();
  }

  static String name(Item item) {
    return GEAR.get(item);
  }

  static void extensions(RegisterClientExtensionsEvent e) {
    var instance = new GearClient();
    for (String name : Equipment.names()) {
      Item item = Equipment.item(name);
      GEAR.put(item, name);
      e.registerItem(instance, item);
    }
  }

  static void properties(FMLClientSetupEvent e) {
    e.enqueueWork(
        () -> {
          var key = Equipment.id("motion");
          for (String name : Equipment.names()) {
            ItemProperties.register(
                Equipment.item(name),
                key,
                (ItemPropertyFunction)
                    (stack, level, entity, seed) -> {
                      if (!VerticalRender.gearMotion()) return 1;
                      if (entity == null) return 0;
                      if (stack.getItem() instanceof Equipment.Pike
                          || stack.getItem() instanceof Equipment.Hammer) {
                        var hand =
                            entity.swingingArm == null
                                ? net.minecraft.world.InteractionHand.MAIN_HAND
                                : entity.swingingArm;
                        if (entity.getItemInHand(hand) != stack) return 0;
                        float t =
                            entity.getAttackAnim(
                                Minecraft.getInstance()
                                    .getTimer()
                                    .getGameTimeDeltaPartialTick(false));
                        return GearMotion.actionFrame(GearMotion.kind(stack), t) / 8f;
                      }
                      if (stack.getItem() instanceof BelayReel
                          && entity.isUsingItem()
                          && entity.getUseItem() == stack)
                        return ((entity.getTicksUsingItem() / (entity.isShiftKeyDown() ? 5 : 2))
                                & 7)
                            / 8f;
                      if (stack.getItem() instanceof Instruments.Gauge
                          && entity instanceof Player p) {
                        float wait = p.getCooldowns().getCooldownPercent(stack.getItem(), 0);
                        return wait <= 0
                            ? 0
                            : GearMotion.actionFrame(GearMotion.Gesture.READ, 1 - wait) / 8f;
                      }
                      return 0;
                    });
          }
        });
  }

  static void keys(RegisterKeyMappingsEvent e) {
    use = new KeyMapping("key.descent.equipment", 71, "key.categories.descent");
    reduce = new KeyMapping("key.descent.gear_motion", -1, "key.categories.descent");
    e.register(use);
    e.register(reduce);
  }

  static void tick(ClientTickEvent.Post e) {
    if (use == null) return;
    var mc = Minecraft.getInstance();
    while (use.consumeClick()) {
      if (mc.player != null && mc.screen == null && mc.player.isAlive() && !mc.player.isSpectator())
        PacketDistributor.sendToServer(new Abilities.Trigger());
    }
    while (reduce.consumeClick()) {
      if (mc.player != null && mc.screen == null) {
        VerticalRender.toggleGearMotion();
        mc.player.displayClientMessage(
            Component.translatable(
                "descent.gear.motion_" + (VerticalRender.gearMotion() ? "on" : "off")),
            true);
      }
    }
  }

  private static Component key() {
    return use == null ? Component.literal("G") : use.getTranslatedKeyMessage();
  }

  private static void tip(ItemTooltipEvent e, String key, ChatFormatting color, Object... args) {
    e.getToolTip().add(Component.translatable("descent.gear.tip." + key, args).withStyle(color));
  }

  private static void info(ItemTooltipEvent e, String key, Object... args) {
    tip(e, key, ChatFormatting.GRAY, args);
  }

  static void tips(ItemTooltipEvent e) {
    var stack = e.getItemStack();
    var item = stack.getItem();
    String name = GEAR.get(item);
    if (name == null) {
      if (e.getEntity() != null
          && e.getEntity().containerMenu instanceof SmithingMenu menu
          && menu.getSlot(3).getItem() == stack
          && menu.getSlot(0).getItem().is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)
          && GEAR.getOrDefault(menu.getSlot(1).getItem().getItem(), "").startsWith("rimeguard_"))
        tip(e, "trade", ChatFormatting.GOLD);
      return;
    }
    if (item instanceof Equipment.Suit suit) {
      var shade =
          switch (suit.family) {
            case VERDITE -> ChatFormatting.GREEN;
            case RIMEGUARD -> ChatFormatting.AQUA;
            case ABYSSAL -> ChatFormatting.LIGHT_PURPLE;
          };
      tip(e, suit.family.key, shade);
      info(e, suit.family.key + ".2", key());
    }
    if (name.startsWith("rimeguard_")) info(e, "upgrade");
    if (Equipment.RELICS.contains(name)
        || name.equals("depth_gauge")
        || name.equals("inlay_pattern")) {
      tip(e, name, ChatFormatting.AQUA);
      info(e, name + ".2", key());
      if (Equipment.RELICS.contains(name)) {
        var band = descent.Caches.Band.values()[Equipment.RELICS.indexOf(name)];
        info(e, "found", band.high, band.low);
      }
    } else if (Equipment.PARTS.contains(name)) info(e, name);
    else if (name.endsWith("_pattern")) {
      String gear = name.substring(0, name.length() - 8);
      int i = Equipment.RELICS.indexOf(gear);
      if (i >= 0) {
        String mineral =
            switch (i) {
              case 0 -> "verdite";
              case 1 -> "rime";
              case 2 -> "ghostglass";
              default -> "echo_opal";
            };
        tip(e, "pattern", ChatFormatting.GOLD, Equipment.item(gear).getDescription());
        info(e, "copy", Component.translatable("item.descent." + mineral + "_shard"));
      }
    }
  }

  @Override
  public HumanoidModel<?> getHumanoidArmorModel(
      LivingEntity who, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> base) {
    if (!(stack.getItem() instanceof ArmorItem piece) || slot != piece.getEquipmentSlot())
      return base;
    return armor.computeIfAbsent(
        piece,
        gear ->
            GearArmorModel.make(
                gear instanceof Equipment.Suit s
                    ? GearArmorModel.Style.valueOf(s.family.name())
                    : GearArmorModel.Style.GHOSTGLASS,
                slot));
  }

  @Override
  public void setupModelAnimations(
      LivingEntity e,
      ItemStack s,
      EquipmentSlot slot,
      Model model,
      float limbSwing,
      float amount,
      float partial,
      float age,
      float yaw,
      float pitch) {
    if (model instanceof GearArmorModel gear)
      gear.update(e, age, amount, VerticalRender.gearMotion());
  }

  @Override
  public boolean applyForgeHandTransform(
      PoseStack pose,
      LocalPlayer player,
      HumanoidArm arm,
      ItemStack stack,
      float partial,
      float equip,
      float swing) {
    if (!VerticalRender.gearMotion()) return false;
    var gesture = GearMotion.kind(stack);
    float phase =
        player.isUsingItem() && player.getUseItem() == stack
            ? player.getTicksUsingItem() + partial
            : 0;
    if (gesture == GearMotion.Gesture.READ) {
      float cd = player.getCooldowns().getCooldownPercent(stack.getItem(), partial);
      phase = GearMotion.inspection(cd);
    }
    return GearMotion.first(
        gesture,
        pose,
        arm == HumanoidArm.RIGHT ? 1 : -1,
        equip,
        GearMotion.timing(name(stack.getItem()), swing),
        phase);
  }
}
