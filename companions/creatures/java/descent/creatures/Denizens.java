package descent.creatures;

import descent.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.registries.*;

public final class Denizens {
  public static final DeferredHolder<EntityType<?>, EntityType<Weaver>> WEAVER =
      CreaturesMod.ENTITIES.register(
          "frost_weaver",
          () ->
              EntityType.Builder.of(Weaver::new, MobCategory.MONSTER)
                  .sized(1.4f, .9f)
                  .build("descent:frost_weaver"));
  public static final DeferredHolder<EntityType<?>, EntityType<Ember>> EMBER =
      CreaturesMod.ENTITIES.register(
          "ember_wisp",
          () ->
              EntityType.Builder.of(Ember::new, MobCategory.MONSTER)
                  .sized(.6f, 1.8f)
                  .fireImmune()
                  .build("descent:ember_wisp"));
  public static final DeferredHolder<EntityType<?>, EntityType<Keeper>>
      FOREMAN = boss("lost_foreman", false),
      KING = boss("cinder_king", true);

  private static DeferredHolder<EntityType<?>, EntityType<Keeper>> boss(String id, boolean hot) {
    return CreaturesMod.ENTITIES.register(
        id,
        () -> {
          var b =
              EntityType.Builder.of(Keeper::new, MobCategory.MONSTER)
                  .sized(.6f, 1.95f)
                  .clientTrackingRange(10);
          if (hot) b.fireImmune();
          return b.build("descent:" + id);
        });
  }

  static void register(IEventBus bus, DeferredRegister.Items items) {
    items.register(
        "frost_weaver_spawn_egg",
        () -> new DeferredSpawnEggItem(WEAVER, 0x284160, 0xA2F5FF, new Item.Properties()));
    items.register(
        "ember_wisp_spawn_egg",
        () -> new DeferredSpawnEggItem(EMBER, 0xA03922, 0xFFD449, new Item.Properties()));
    items.register(
        "lost_foreman_spawn_egg",
        () -> new DeferredSpawnEggItem(FOREMAN, 0x414856, 0xC6CED3, new Item.Properties()));
    items.register(
        "cinder_king_spawn_egg",
        () -> new DeferredSpawnEggItem(KING, 0x381823, 0xFF912F, new Item.Properties()));
    bus.addListener(Denizens::attributes);
    bus.addListener(Denizens::placements);
    items.registerItem(
        "resonance_bell", Bell::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));
    items.registerSimpleItem("foreman_seal", new Item.Properties().rarity(Rarity.RARE));
    items.registerSimpleItem(
        "cinder_crown", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
  }

  private static void attributes(EntityAttributeCreationEvent e) {
    e.put(WEAVER.get(), Spider.createAttributes().add(Attributes.MAX_HEALTH, 19).build());
    e.put(
        EMBER.get(),
        Blaze.createAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.SCALE, .72).build());
    for (var type : java.util.List.of(FOREMAN.get(), KING.get())) {
      boolean king = type == KING.get();
      e.put(
          type,
          Zombie.createAttributes()
              .add(Attributes.MAX_HEALTH, king ? 175 : 110)
              .add(Attributes.KNOCKBACK_RESISTANCE, .65)
              .add(Attributes.ATTACK_DAMAGE, king ? 7 : 5)
              .add(Attributes.MOVEMENT_SPEED, .265)
              .add(Attributes.SCALE, 1.35)
              .build());
    }
  }

  private static void placements(RegisterSpawnPlacementsEvent e) {
    e.register(
        WEAVER.get(),
        SpawnPlacementTypes.ON_GROUND,
        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
        Monster::checkMonsterSpawnRules,
        RegisterSpawnPlacementsEvent.Operation.REPLACE);
    e.register(
        EMBER.get(),
        SpawnPlacementTypes.ON_GROUND,
        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
        Monster::checkAnyLightMonsterSpawnRules,
        RegisterSpawnPlacementsEvent.Operation.REPLACE);
  }

  public static final class Weaver extends Spider {
    Weaver(EntityType<? extends Spider> type, Level world) {
      super(type, world);
    }

    @Override
    public boolean doHurtTarget(Entity victim) {
      if (!super.doHurtTarget(victim)) return false;
      if (victim instanceof LivingEntity living)
        living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
      return true;
    }

    @Override
    public void aiStep() {
      super.aiStep();
      if (level().isClientSide && tickCount % 3 == 0)
        level()
            .addParticle(
                ParticleTypes.SNOWFLAKE, getRandomX(.7), getY(.6), getRandomZ(.7), 0, .02, 0);
    }
  }

  public static final class Ember extends Blaze {
    Ember(EntityType<? extends Blaze> type, Level world) {
      super(type, world);
    }

    @Override
    protected void customServerAiStep() {
      super.customServerAiStep();
      var prey = getTarget();
      if (prey != null && tickCount % 60 == 0 && distanceToSqr(prey) < 16) {
        Vec3 away = position().subtract(prey.position()).normalize();
        setDeltaMovement(away.scale(.65).add(0, .25, 0));
        ((ServerLevel) level())
            .sendParticles(ParticleTypes.FLAME, getX(), getY(.5), getZ(), 9, .25, .25, .25, .05);
      }
    }
  }

  public static final class Keeper extends Zombie {
    // One timestamp for a windup, including clients that start tracking mid-attack.
    private static final EntityDataAccessor<Long> WAVE =
        SynchedEntityData.defineId(Keeper.class, EntityDataSerializers.LONG);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
      super.defineSynchedData(data);
      data.define(WAVE, -1L);
    }

    public float waveTime(float partial) {
      long start = entityData.get(WAVE);
      return start < 0 ? -1 : level().getGameTime() - start + partial;
    }

    private final ServerBossEvent bar;
    private final boolean hot;
    private int charge = 0, period;

    Keeper(EntityType<? extends Zombie> type, Level l) {
      super(type, l);
      hot = type == KING.get();
      bar =
          new ServerBossEvent(
              type.getDescription(),
              hot ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.BLUE,
              BossEvent.BossBarOverlay.PROGRESS);
      xpReward = hot ? 70 : 45;
      setPersistenceRequired();
      setItemSlot(EquipmentSlot.HEAD, new ItemStack(hot ? Items.GOLDEN_HELMET : Items.IRON_HELMET));
      setItemSlot(
          EquipmentSlot.CHEST,
          new ItemStack(hot ? Items.GOLDEN_CHESTPLATE : Items.CHAINMAIL_CHESTPLATE));
      setItemSlot(
          EquipmentSlot.MAINHAND, new ItemStack(hot ? Items.GOLDEN_SWORD : Items.IRON_PICKAXE));
      for (var slot : EquipmentSlot.values())
        if (slot != EquipmentSlot.BODY) setDropChance(slot, 0f);
    }

    @Override
    protected boolean convertsInWater() {
      return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer p) {
      super.startSeenByPlayer(p);
      bar.addPlayer(p);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer p) {
      bar.removePlayer(p);
      super.stopSeenByPlayer(p);
    }

    @Override
    protected void customServerAiStep() {
      super.customServerAiStep();
      bar.setProgress(getHealth() / getMaxHealth());
      if (getTarget() == null) {
        if (charge != 0) entityData.set(WAVE, -1L);
        charge = 0;
        return;
      }
      // Latch the phase at the start of a swing so crossing half health cannot skip its warning.
      if (charge == 0) period = getHealth() < getMaxHealth() * .5 ? 72 : 108;
      if (++charge < period - 20) return;
      double reach = hot ? 5.5 : 4;
      var l = (ServerLevel) level();
      if (charge == period - 20) {
        entityData.set(WAVE, level().getGameTime());
        playSound(SoundEvents.ANVIL_LAND, .55f, hot ? .8f : 1.2f);
      }
      if (charge % 4 == 0)
        for (int i = 0; i < 24; i++) {
          double angle = i * Math.PI / 12;
          l.sendParticles(
              hot ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE,
              getX() + reach * Math.cos(angle),
              getY() + .2,
              getZ() + reach * Math.sin(angle),
              1,
              0,
              0,
              0,
              .015);
        }
      if (charge < period) return;
      charge = 0;
      for (var p : l.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(reach))) {
        if (p.isCreative()
            || p.isSpectator()
            || distanceToSqr(p) > reach * reach
            || !hasLineOfSight(p)) continue;
        if (p.hurt(damageSources().mobAttack(this), hot ? 7 : 5)) {
          if (hot) p.igniteForSeconds(4);
          else p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), this);
          p.knockback(.65, getX() - p.getX(), getZ() - p.getZ());
        }
      }
    }
  }

  static final class Bell extends Item {
    Bell(Properties props) {
      super(props);
    }

    public void appendHoverText(
        ItemStack stack,
        Item.TooltipContext ctx,
        java.util.List<Component> text,
        TooltipFlag flag) {
      text.add(
          Component.translatable("descent.bell.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
      if (!net.neoforged.fml.ModList.get().isLoaded("descent_inhabitants"))
        text.add(
            Component.translatable("descent.bell.solo")
                .withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
      var pos = ctx.getClickedPos();
      if (!ctx.getLevel().getBlockState(pos).is(Blocks.CHISELED_DEEPSLATE))
        return InteractionResult.PASS;
      if (ctx.getLevel().isClientSide) return InteractionResult.SUCCESS;
      if (!(ctx.getPlayer() instanceof ServerPlayer p) || p.isSpectator())
        return InteractionResult.FAIL;
      var l = p.serverLevel();
      int y = pos.getY();
      boolean ocean = Depth.hadal(l);
      boolean king = y <= (ocean ? -1898 : -1660);
      if (!Gates.active(l)
          || (!king && (y > (ocean ? -1119 : -640) || y <= Depth.netherTop(l)))
          || l.getDifficulty() == Difficulty.PEACEFUL) {
        p.displayClientMessage(
            Component.translatable(
                ocean ? "descent.bell.hadal" : "descent.bell.depth",
                Integer.toString(Depth.netherTop(l) + 1)),
            true);
        return InteractionResult.FAIL;
      }
      boolean iron =
          p.isShiftKeyDown() && !net.neoforged.fml.ModList.get().isLoaded("descent_inhabitants");
      Mob boss =
          iron ? Raiders.foe(king ? 7 : 3).create(l) : (king ? KING : FOREMAN).get().create(l);
      if (boss == null) return InteractionResult.FAIL;
      boss.moveTo(pos.above(), 0, 0);
      if (!l.getBlockState(pos.above()).isAir()
          || !l.getBlockState(pos.above(2)).isAir()
          || !l.getBlockState(pos.above(3)).isAir()
          || !l.noCollision(boss)
          || l.containsAnyLiquid(boss.getBoundingBox())
          || !l.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox()).isEmpty()
          || !l.getEntitiesOfClass(Keeper.class, new AABB(pos).inflate(48)).isEmpty()
          || !l.getEntitiesOfClass(Invader.class, new AABB(pos).inflate(48), Invader::boss)
              .isEmpty()) {
        p.displayClientMessage(Component.translatable("descent.bell.space"), true);
        return InteractionResult.FAIL;
      }
      if (!l.addFreshEntity(boss)) return InteractionResult.FAIL;
      boss.setTarget(p);
      ctx.getItemInHand().consume(1, p);
      l.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1, .6f);
      return InteractionResult.CONSUME;
    }
  }

  private Denizens() {}
}
