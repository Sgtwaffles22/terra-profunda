package descent.creatures;

import descent.*;
import descent.api.Links;
import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class Invader extends Monster implements Links.Raider {
  private static final EntityDataAccessor<Integer> PLATES =
      SynchedEntityData.defineId(Invader.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Long> STEAM =
      SynchedEntityData.defineId(Invader.class, EntityDataSerializers.LONG);
  private ServerBossEvent bar;
  private UUID guard, client;
  private int elapsed, period;

  public Invader(EntityType<? extends Monster> type, Level l) {
    super(type, l);
    if (boss()) {
      bar =
          new ServerBossEvent(
              type.getDescription(),
              BossEvent.BossBarColor.YELLOW,
              BossEvent.BossBarOverlay.NOTCHED_6);
      setPersistenceRequired();
      xpReward = 110;
    }
  }

  public boolean boss() {
    return Raiders.id(this).equals("iron_sovereign") || colossus();
  }

  boolean colossus() {
    return Raiders.id(this).equals("iron_colossus");
  }

  public int plates() {
    return entityData.get(PLATES);
  }

  public int phase() {
    return !boss()
        ? 0
        : 1
            + (getHealth() <= getMaxHealth() * 2 / 3 ? 1 : 0)
            + (getHealth() <= getMaxHealth() / 3 ? 1 : 0);
  }

  public float steam(float partial) {
    long start = entityData.get(STEAM);
    return start < 0 ? -1 : level().getGameTime() - start + partial;
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(PLATES, 3);
    b.define(STEAM, -1L);
  }

  @Override
  protected void registerGoals() {
    goalSelector.addGoal(0, new FloatGoal(this));
    goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, true));
    goalSelector.addGoal(2, new MoveTowardsRestrictionGoal(this, 1));
    goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, .85, 140));
    goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 10));
    targetSelector.addGoal(1, new HurtByTargetGoal(this));
    targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    if (!boss() && !Raiders.id(this).equals("tunnel_crawler"))
      targetSelector.addGoal(
          3,
          new NearestAttackableTargetGoal<>(
              this, Mob.class, 10, true, false, m -> m instanceof Links.Resident));
  }

  public void defendAgainst(BlockPos pos, UUID watch, UUID player) {
    guard = watch;
    client = player;
    restrictTo(pos, 18);
  }

  @Override
  public void die(DamageSource source) {
    if (!isDeadOrDying() || !dead) {
      if (guard != null
          && level() instanceof ServerLevel l
          && l.getEntity(guard) instanceof Links.Resident c
          && l.getPlayerByUUID(client) instanceof ServerPlayer p
          && p.distanceToSqr((Mob) c) < 48 * 48) c.victory(p);
      if (colossus() && level() instanceof ServerLevel) {
        var upgrade = Links.item("gearbox_upgrade");
        spawnAtLocation(
            upgrade == net.minecraft.world.item.Items.AIR
                ? net.minecraft.world.item.Items.NETHERITE_SCRAP
                : upgrade);
        spawnAtLocation(new net.minecraft.world.item.ItemStack(Raiders.item("machine_plate"), 4));
      }
      guard = null;
    }
    super.die(source);
  }

  @Override
  public void startSeenByPlayer(ServerPlayer p) {
    super.startSeenByPlayer(p);
    if (bar != null) bar.addPlayer(p);
  }

  @Override
  public void stopSeenByPlayer(ServerPlayer p) {
    super.stopSeenByPlayer(p);
    if (bar != null) bar.removePlayer(p);
  }

  @Override
  public void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    t.putInt("Plates", plates());
    if (guard != null) {
      t.putUUID("Watch", guard);
      t.putUUID("Client", client);
    }
  }

  @Override
  public void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    if (boss() && t.contains("Plates")) armor(t.getInt("Plates"));
    if (t.hasUUID("Watch") && t.hasUUID("Client")) {
      guard = t.getUUID("Watch");
      client = t.getUUID("Client");
    }
  }

  private void armor(int count) {
    entityData.set(PLATES, count);
    getAttribute(Attributes.ARMOR).setBaseValue(1 + 5 * count);
  }

  @Override
  public boolean hurt(DamageSource source, float amount) {
    if (!super.hurt(source, amount)) return false;
    if (boss() && !level().isClientSide) {
      float fraction = getHealth() / getMaxHealth();
      int count = fraction <= .2f ? 0 : fraction <= .47f ? 1 : fraction <= .74f ? 2 : 3;
      if (count < plates()) {
        armor(count);
        playSound(SoundEvents.ANVIL_BREAK, .8f, .65f);
        ((ServerLevel) level())
            .sendParticles(ParticleTypes.CRIT, getX(), getY() + 2, getZ(), 28, .7, .5, .7, .3);
      }
    }
    return true;
  }

  @Override
  public boolean doHurtTarget(Entity victim) {
    if (!super.doHurtTarget(victim)) return false;
    if (Raiders.id(this).equals("ashen_legion")) victim.igniteForSeconds(3);
    if (Raiders.id(this).equals("hollowed") && victim instanceof LivingEntity living)
      living.addEffect(
          new net.minecraft.world.effect.MobEffectInstance(
              net.minecraft.world.effect.MobEffects.WEAKNESS, 70));
    return true;
  }

  @Override
  protected void customServerAiStep() {
    super.customServerAiStep();
    if (bar == null) {
      var prey = getTarget();
      if (prey != null && tickCount % 20 == 0) {
        double d = distanceToSqr(prey);
        switch (Raiders.id(this)) {
          case "tunnel_crawler" -> {
            if (d < 42 && onGround() && hasLineOfSight(prey)) {
              setDeltaMovement(
                  prey.position().subtract(position()).normalize().scale(.65).add(0, .36, 0));
              hasImpulse = true;
            }
          }
          case "rail_stalker" -> {
            if (prey.getVehicle() != null
                    && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .getKey(prey.getVehicle().getType())
                        .equals(Links.key("rail_motor"))
                || prey.getVehicle()
                    instanceof net.minecraft.world.entity.vehicle.AbstractMinecart) {
              getNavigation().moveTo(prey, 1.65);
              if (d < 9) doHurtTarget(prey);
            }
          }
          case "scrap_golem" -> {
            if (d < 16 && tickCount % 60 == 0)
              prey.knockback(1.2, getX() - prey.getX(), getZ() - prey.getZ());
          }
        }
      }
      return;
    }
    bar.setProgress(getHealth() / getMaxHealth());
    if (getTarget() == null) {
      elapsed = 0;
      entityData.set(STEAM, -1L);
      return;
    }
    if (colossus() && phase() > 1 && tickCount % 70 == 0 && hasLineOfSight(getTarget())) {
      var aim = getTarget().position().subtract(position()).normalize();
      setDeltaMovement(aim.x * 1.25, .36, aim.z * 1.25);
      hasImpulse = true;
      playSound(SoundEvents.ANVIL_LAND, .9f, .6f);
    }
    if (elapsed == 0) period = 136 - phase() * 24;
    if (++elapsed < period - 22) return;
    if (elapsed == period - 22) {
      entityData.set(STEAM, level().getGameTime());
      playSound(SoundEvents.FIRE_EXTINGUISH, 1, .6f);
    }
    int radius = period == 112 ? 4 : period == 88 ? 5 : 6;
    if (colossus()) radius += 2;
    var l = (ServerLevel) level();
    if (elapsed % 3 == 0)
      for (int i = 0; i < 28; i++) {
        double angle = i * Math.PI / 14;
        l.sendParticles(
            ParticleTypes.CLOUD,
            getX() + radius * Math.sin(angle),
            getY() + .3,
            getZ() + radius * Math.cos(angle),
            1,
            0,
            0,
            0,
            .01);
      }
    if (elapsed < period) return;
    elapsed = 0;
    l.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1, getZ(), 85, 1.5, 1, 1.5, .25);
    for (var p : l.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(radius))) {
      if (p.isCreative()
          || p.isSpectator()
          || !hasLineOfSight(p)
          || distanceToSqr(p) > radius * radius) continue;
      if (p.hurt(damageSources().mobAttack(this), radius + 3))
        p.knockback(radius * .2, getX() - p.getX(), getZ() - p.getZ());
    }
  }
}
