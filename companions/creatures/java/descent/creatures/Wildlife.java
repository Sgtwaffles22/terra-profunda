package descent.creatures;

import descent.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.*;

public final class Wildlife {
  public static DeferredBlock<Bloom> BLOOM;
  public static DeferredItem<Item> POD;

  private static <T extends Mob> DeferredHolder<EntityType<?>, EntityType<T>> animal(
      String name, EntityType.EntityFactory<T> f, MobCategory cat, float w, float h) {
    return CreaturesMod.ENTITIES.register(
        name,
        () ->
            EntityType.Builder.of(f, cat)
                .sized(w, h)
                .clientTrackingRange(6)
                .build("descent:" + name));
  }

  public static final DeferredHolder<EntityType<?>, EntityType<Moth>> MOTH =
      animal("lantern_moth", Moth::new, MobCategory.AMBIENT, .48f, .45f);
  public static final DeferredHolder<EntityType<?>, EntityType<Grazer>> GRAZER =
      animal("shale_grazer", Grazer::new, MobCategory.CREATURE, .94f, 1.18f);
  public static final DeferredHolder<EntityType<?>, EntityType<Hunter>> HUNTER =
      animal("gloam_stalker", Hunter::new, MobCategory.MONSTER, .86f, .95f);

  static void register(
      IEventBus bus, DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    POD =
        items.registerSimpleItem(
            "lumen_pod",
            new Item.Properties()
                .food(
                    new net.minecraft.world.food.FoodProperties.Builder()
                        .nutrition(3)
                        .saturationModifier(.35f)
                        .build()));
    BLOOM =
        blocks.registerBlock(
            "lantern_bloom",
            Bloom::new,
            BlockBehaviour.Properties.of()
                .strength(.45f)
                .sound(SoundType.MOSS)
                .randomTicks()
                .lightLevel(s -> 4 + s.getValue(Bloom.AGE) * 4));
    items.registerSimpleBlockItem(BLOOM);
    for (var animal : java.util.List.of(MOTH, GRAZER, HUNTER))
      items.register(
          animal.getId().getPath() + "_spawn_egg",
          () -> new DeferredSpawnEggItem(animal, 0xffffff, 0xffffff, new Item.Properties()));
    bus.addListener(Wildlife::attributes);
  }

  static void attributes(EntityAttributeCreationEvent e) {
    e.put(MOTH.get(), Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).build());
    e.put(
        GRAZER.get(),
        Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 22)
            .add(Attributes.MOVEMENT_SPEED, .22)
            .build());
    e.put(
        HUNTER.get(),
        Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, 26)
            .add(Attributes.MOVEMENT_SPEED, .30)
            .add(Attributes.ATTACK_DAMAGE, 5)
            .build());
  }

  public static class Bloom extends Block {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_2;
    public static final BooleanProperty WILD = BooleanProperty.create("wild");

    Bloom(Properties p) {
      super(p);
      registerDefaultState(defaultBlockState().setValue(AGE, 2).setValue(WILD, true));
    }

    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
      return defaultBlockState().setValue(WILD, false);
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
      b.add(AGE, WILD);
    }

    protected InteractionResult useWithoutItem(
        BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
      if (s.getValue(AGE) != 2) return InteractionResult.PASS;
      if (!l.isClientSide) {
        l.setBlock(pos, s.setValue(AGE, 0), 3);
        popResource(l, pos.above(), new ItemStack(POD.get(), 2));
      }
      return InteractionResult.sidedSuccess(l.isClientSide);
    }

    protected void randomTick(BlockState s, ServerLevel l, BlockPos pos, RandomSource r) {
      if (s.getValue(AGE) < 2) {
        if (r.nextInt(3) == 0) grow(l, pos);
        return;
      }
      if (!s.getValue(WILD)
          || r.nextInt(8) != 0
          || !l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
          || !l.getBlockState(pos.above()).isAir()) return;
      var player = l.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 64, false);
      if (player == null || player.distanceToSqr(Vec3.atCenterOf(pos)) < 144) return;
      var local =
          l.getEntitiesOfClass(
              Mob.class,
              new AABB(pos).inflate(24, 10, 24),
              m -> m instanceof Moth || m instanceof Grazer || m instanceof Hunter);
      if (local.size() >= 5) return;
      int roll = r.nextInt(10);
      boolean predator =
          roll == 0
              && l.getDifficulty() != Difficulty.PEACEFUL
              && local.stream().anyMatch(Grazer.class::isInstance)
              && local.stream().noneMatch(Hunter.class::isInstance);
      Mob m =
          predator
              ? HUNTER.get().create(l)
              : roll < 6 ? MOTH.get().create(l) : GRAZER.get().create(l);
      if (m == null) return;
      m.moveTo(Vec3.atBottomCenterOf(pos.above()));
      if (l.noCollision(m) && !l.containsAnyLiquid(m.getBoundingBox())) l.addFreshEntity(m);
    }

    public static void grow(ServerLevel l, BlockPos pos) {
      var s = l.getBlockState(pos);
      if (s.is(BLOOM.get()) && s.getValue(AGE) < 2) {
        l.setBlock(pos, s.cycle(AGE), 3);
        l.sendParticles(
            net.minecraft.core.particles.ParticleTypes.GLOW,
            pos.getX() + .5,
            pos.getY() + 1,
            pos.getZ() + .5,
            4,
            .2,
            .25,
            .2,
            .03);
      }
    }
  }

  public static final class Moth extends PathfinderMob {
    BlockPos flower;

    public Moth(EntityType<? extends Moth> t, Level l) {
      super(t, l);
      setNoGravity(true);
    }

    public void aiStep() {
      super.aiStep();
      if (!(level() instanceof ServerLevel l) || !isEffectiveAi() || tickCount % 10 != 0) return;
      if (flower == null && tickCount % 60 != 0) return;
      if (flower == null
          || !flower.closerToCenterThan(position(), 8)
          || !l.getBlockState(flower).is(BLOOM.get())) {
        flower =
            BlockPos.findClosestMatch(
                    blockPosition(),
                    3,
                    3,
                    p -> l.hasChunkAt(p) && l.getBlockState(p).is(BLOOM.get()))
                .map(BlockPos::immutable)
                .orElse(null);
      }
      if (flower != null
          && flower.above().closerToCenterThan(position(), 1.6)
          && tickCount % 160 == 0) Bloom.grow(l, flower);
      var target =
          Vec3.atCenterOf(flower == null ? blockPosition() : flower.above())
              .add(
                  random.nextDouble() * 2 - 1,
                  random.nextDouble() * .9,
                  random.nextDouble() * 2 - 1);
      var v = target.subtract(position()).normalize().scale(.16);
      setDeltaMovement(v);
      setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
    }
  }

  public static final class Grazer extends PathfinderMob {
    long next;

    public Grazer(EntityType<? extends Grazer> t, Level l) {
      super(t, l);
    }

    protected void registerGoals() {
      goalSelector.addGoal(0, new FloatGoal(this));
      goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Hunter.class, 10, 1.25, 1.5));
      goalSelector.addGoal(2, new TemptGoal(this, 1, Ingredient.of(POD.get()), false));
      goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, .85));
    }

    public void aiStep() {
      super.aiStep();
      if (level() instanceof ServerLevel l
          && tickCount % 100 == 0
          && getHealth() < getMaxHealth()
          && net.neoforged.neoforge.event.EventHooks.canEntityGrief(l, this)) {
        var b = blockPosition().below();
        var s = l.getBlockState(b);
        if (s.is(BLOOM.get()) && s.getValue(Bloom.AGE) == 2) {
          l.setBlock(b, s.setValue(Bloom.AGE, 0), 3);
          heal(4);
        }
      }
    }

    protected InteractionResult mobInteract(Player p, InteractionHand h) {
      var stack = p.getItemInHand(h);
      if (!stack.is(POD.get()) || level().getGameTime() < next) return super.mobInteract(p, h);
      if (!level().isClientSide) {
        next = level().getGameTime() + 1200;
        stack.consume(1, p);
        heal(6);
        spawnAtLocation(Items.AMETHYST_SHARD);
        level().broadcastEntityEvent(this, (byte) 7);
      }
      return InteractionResult.sidedSuccess(level().isClientSide);
    }

    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag t) {
      super.addAdditionalSaveData(t);
      t.putLong("ShedAt", next);
    }

    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag t) {
      super.readAdditionalSaveData(t);
      next = t.getLong("ShedAt");
    }
  }

  public static final class Hunter extends Monster {
    public Hunter(EntityType<? extends Hunter> t, Level l) {
      super(t, l);
    }

    protected void registerGoals() {
      goalSelector.addGoal(0, new FloatGoal(this));
      goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.12, true));
      goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1));
      targetSelector.addGoal(1, new HurtByTargetGoal(this));
      targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Grazer.class, true));
      targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }
  }
}
