package descent.gear;

import static descent.gear.Equipment.Family.*;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** All gameplay decisions are made here on the server. The client can only request a use. */
public final class Abilities {
  private Abilities() {}

  public record Trigger() implements CustomPacketPayload {
    static final Type<Trigger> TYPE = new Type<>(Equipment.id("gear_use"));

    public Type<Trigger> type() {
      return TYPE;
    }
  }

  public record Pulse(int wearer, int kind, int ticks) implements CustomPacketPayload {
    static final Type<Pulse> TYPE = new Type<>(Equipment.id("gear_pulse"));

    public Type<Pulse> type() {
      return TYPE;
    }
  }

  public static final int LAMP = 0, SHIELD = 1, ECHO = 2, VISOR = 3;
  public static final String VISUAL = "descent:gear_fx_";

  static void register(IEventBus mod) {
    mod.addListener(Abilities::packets);
    var events = NeoForge.EVENT_BUS;
    events.addListener(EventPriority.LOWEST, Abilities::damage);
    events.addListener(Abilities::attack);
    events.addListener(Abilities::track);
    events.addListener(Abilities::login);
    events.addListener(Abilities::respawn);
    events.addListener(Abilities::change);
    BelayReel.register(mod);
  }

  private static void packets(RegisterPayloadHandlersEvent e) {
    // NeoForge delivers both handlers on the main thread by default.
    var r = e.registrar("3.8");
    r.playToServer(
        Trigger.TYPE,
        StreamCodec.unit(new Trigger()),
        (pkt, c) -> {
          if (c.player() instanceof ServerPlayer sp) activate(sp);
        });
    r.playToClient(
        Pulse.TYPE,
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            Pulse::wearer,
            ByteBufCodecs.VAR_INT,
            Pulse::kind,
            ByteBufCodecs.VAR_INT,
            Pulse::ticks,
            Pulse::new),
        (pkt, c) -> {
          var level = c.player().level();
          var target = level.getEntity(pkt.wearer());
          if (target instanceof Player && pkt.kind() >= LAMP && pkt.kind() <= VISOR)
            target
                .getPersistentData()
                .putLong(
                    VISUAL + pkt.kind(), level.getGameTime() + Math.clamp(pkt.ticks(), 0, 1800));
        });
    BelayReel.packets(r);
  }

  private static long time(ServerPlayer p) {
    return p.serverLevel().getServer().overworld().getGameTime();
  }

  private static CompoundTag saved(ServerPlayer p) {
    var tag = p.getPersistentData();
    if (!tag.contains(Player.PERSISTED_NBT_TAG, 10))
      tag.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
    return tag.getCompound(Player.PERSISTED_NBT_TAG);
  }

  public static int remaining(ServerPlayer p, String key) {
    return Math.clamp(saved(p).getLong("descent:cooldown_" + key) - time(p), 0, 1800);
  }

  static boolean ready(ServerPlayer p, String key) {
    return remaining(p, key) == 0;
  }

  static void waitFor(ServerPlayer p, String key, int ticks) {
    saved(p).putLong("descent:cooldown_" + key, time(p) + ticks);
  }

  private static void pulse(ServerPlayer p, int kind, int ticks) {
    if (!(p instanceof FakePlayer))
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Pulse(p.getId(), kind, ticks));
  }

  private static void sync(ServerPlayer wearer, ServerPlayer viewer) {
    if (viewer instanceof FakePlayer) return;
    int shield = remaining(wearer, "shield");
    if (shield > 0)
      PacketDistributor.sendToPlayer(viewer, new Pulse(wearer.getId(), SHIELD, shield));
    int lamp = remaining(wearer, "lamp") - 800;
    if (lamp > 0 && wearer.hasEffect(MobEffects.NIGHT_VISION))
      PacketDistributor.sendToPlayer(viewer, new Pulse(wearer.getId(), LAMP, lamp));
  }

  private static void login(PlayerEvent.PlayerLoggedInEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) sync(p, p);
  }

  private static void respawn(PlayerEvent.PlayerRespawnEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) sync(p, p);
  }

  private static void change(PlayerEvent.PlayerChangedDimensionEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) sync(p, p);
  }

  private static void track(PlayerEvent.StartTracking e) {
    if (e.getTarget() instanceof ServerPlayer p && e.getEntity() instanceof ServerPlayer v) {
      sync(p, v);
      BelayReel.sync(p, v);
    }
  }

  public static Equipment.Family fullSet(Player p) {
    if (!(p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof Equipment.Suit head))
      return null;
    for (EquipmentSlot slot : ARMOR) {
      if (!(p.getItemBySlot(slot).getItem() instanceof Equipment.Suit piece)
          || piece.family != head.family
          || piece.getEquipmentSlot() != slot) return null;
    }
    return head.family;
  }

  private static final EquipmentSlot[] ARMOR = {
    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
  };

  public static void activate(ServerPlayer p) {
    if (p.isSpectator() || !p.isAlive() || !ready(p, "input")) return;
    waitFor(p, "input", 5);
    var head = p.getItemBySlot(EquipmentSlot.HEAD);
    if (head.getItem() instanceof Instruments.Visor) {
      Instruments.locate(p, head);
      pulse(p, VISOR, 24);
      Instruments.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.6f);
      return;
    }
    var set = fullSet(p);
    if (set == null) {
      Instruments.tell(p, "need_set");
      return;
    }
    int left = remaining(p, set == VERDITE ? "lamp" : set == RIMEGUARD ? "shield" : "echo");
    if (left > 0) {
      Instruments.tell(p, "cooldown", Math.ceilDiv(left, 20));
      return;
    }
    if (set != VERDITE) {
      Instruments.tell(p, set == RIMEGUARD ? "shield_ready" : "echo_ready");
      return;
    }
    var active = p.getEffect(MobEffects.NIGHT_VISION);
    if (active != null
        && (active.isInfiniteDuration()
            || active.getAmplifier() > 0
            || active.getDuration() >= 400)) {
      Instruments.tell(p, "already_lit");
      return;
    }
    if (p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false, true))) {
      waitFor(p, "lamp", 1200);
      pulse(p, LAMP, 400);
      Instruments.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.1f);
      Instruments.tell(p, "lamplight");
    }
  }

  private static void attack(AttackEntityEvent e) {
    var p = e.getEntity();
    if (p.getMainHandItem().getItem() instanceof Equipment.Pike
        && (!p.canInteractWithEntity(e.getTarget(), 0) || !p.hasLineOfSight(e.getTarget())))
      e.setCanceled(true);
  }

  private static void damage(LivingDamageEvent.Pre e) {
    if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getNewDamage() > 0)) return;
    float damage = e.getNewDamage();
    float reduced = guard(p, e.getSource(), damage);
    if (reduced < damage) e.setNewDamage(reduced);
  }

  /** NeoForge invokes Pre after armour and before absorption hearts. */
  public static float guard(ServerPlayer p, DamageSource source, float damage) {
    if (!(damage > 0) || !p.isAlive() || p.isSpectator() || p.isInvulnerableTo(source))
      return damage;
    var set = fullSet(p);
    if (set == RIMEGUARD
        && source.is(DamageTypeTags.IS_FIRE)
        && !p.fireImmune()
        && !p.hasEffect(MobEffects.FIRE_RESISTANCE)
        && ready(p, "shield")) {
      waitFor(p, "shield", 1800);
      p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 120, 0, false, false, true));
      pulse(p, SHIELD, 1800);
      Instruments.sound(p, SoundEvents.FIRE_EXTINGUISH, 1.35f);
      Instruments.tell(p, "heat_shield");
      return Math.max(0, damage - 6);
    }
    if (set == ABYSSAL
        && p.getHealth() + p.getAbsorptionAmount() - damage <= 8
        && damage > p.getAbsorptionAmount()
        && source.getEntity() instanceof Enemy
        && source.getDirectEntity() == source.getEntity()
        && !source.is(DamageTypeTags.IS_PROJECTILE)
        && !source.is(DamageTypeTags.IS_EXPLOSION)
        && !source.is(DamageTypeTags.IS_FIRE)
        && !source.is(DamageTypeTags.IS_FALL)
        && ready(p, "echo")) {
      waitFor(p, "echo", 1800);
      pulse(p, ECHO, 22);
      Instruments.sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, .65f);
      Instruments.tell(p, "echo_guard");
      return Math.max(0, damage - 8);
    }
    return damage;
  }
}
