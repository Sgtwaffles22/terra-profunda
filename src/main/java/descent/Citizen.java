package descent;

import static net.minecraft.world.item.Items.*;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.Level;

/**
 * A persistent trader with local contracts. Offers are generated once and saved by the merchant.
 */
public final class Citizen extends AbstractVillager {
  private BlockPos home;
  private long restock;
  private MerchantOffers visible;
  private long lastDefense;
  private int greeting;
  private boolean distant;

  // Throttle navigation and targeting when the district has no nearby players.
  @Override
  public boolean isEffectiveAi() {
    return super.isEffectiveAi()
        && (!distant || isTrading() || hurtTime > 0 || getTarget() != null);
  }

  public Citizen(EntityType<? extends AbstractVillager> t, Level l) {
    super(t, l);
    setPersistenceRequired();
  }

  public int job() {
    return Guild.JOBS.indexOf(Guild.id(this));
  }

  public void settle(BlockPos pos) {
    home = pos.immutable();
    restrictTo(home, 15);
  }

  public BlockPos home() {
    return home == null ? blockPosition() : home;
  }

  @Override
  protected void registerGoals() {
    goalSelector.addGoal(0, new FloatGoal(this));
    goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
    goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
    if (job() == 4 || job() == 13) {
      goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.08, true));
      targetSelector.addGoal(
          1,
          new NearestAttackableTargetGoal<>(
              this,
              Monster.class,
              15,
              true,
              false,
              m -> !(m instanceof Creeper) && isWithinRestriction(m.blockPosition())));
    } else goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Monster.class, 6, 1, 1.2));
    goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 1));
    goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .7, 160));
    goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6));
    goalSelector.addGoal(7, new RandomLookAroundGoal(this));
  }

  @Override
  public AgeableMob getBreedOffspring(ServerLevel l, AgeableMob m) {
    return null;
  }

  @Override
  public boolean showProgressBar() {
    return false;
  }

  @Override
  public boolean canRestock() {
    return true;
  }

  @Override
  public boolean removeWhenFarAway(double d) {
    return false;
  }

  public float greeting(float partial) {
    return Math.max(0, greeting - partial);
  }

  @Override
  public void handleEntityEvent(byte event) {
    if (event == 74) greeting = 22;
    else super.handleEntityEvent(event);
  }

  @Override
  public void aiStep() {
    if (!level().isClientSide && (tickCount + getId()) % 60 == 0)
      distant =
          level().getNearestPlayer(getX(), getY(), getZ(), job() == 13 ? 64 : 40, false) == null;
    super.aiStep();
    if (greeting > 0) greeting--;
  }

  @Override
  public void addAdditionalSaveData(CompoundTag tag) {
    var view = visible;
    visible = null;
    super.addAdditionalSaveData(tag);
    visible = view;
    if (home != null) tag.putLong("Town", home.asLong());
    tag.putLong("Restock", restock);
    tag.putLong("Alarm", lastDefense);
  }

  @Override
  public void readAdditionalSaveData(CompoundTag tag) {
    super.readAdditionalSaveData(tag);
    if (tag.contains("Town")) settle(BlockPos.of(tag.getLong("Town")));
    restock = tag.getLong("Restock");
    lastDefense = tag.getLong("Alarm");
  }

  private CompoundTag record(Player p) {
    var root = p.getPersistentData();
    if (!root.contains(Player.PERSISTED_NBT_TAG))
      root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
    var saved = root.getCompound(Player.PERSISTED_NBT_TAG);
    String key =
        "descent.guild."
            + level().dimension().location()
            + "."
            + (home == null ? getUUID() : home.asLong());
    if (!saved.contains(key)) saved.put(key, new CompoundTag());
    return saved.getCompound(key);
  }

  public int reputation(Player p) {
    return record(p).getInt("Trust");
  }

  private void credit(Player p, int score) {
    int total = Math.min(100, reputation(p) + score);
    record(p).putInt("Trust", total);
    p.displayClientMessage(Component.translatable("descent.trust", total), true);
    level().broadcastEntityEvent(this, (byte) 74);
  }

  @Override
  public void setTradingPlayer(Player p) {
    super.setTradingPlayer(p);
    if (p == null) visible = null;
  }

  @Override
  public MerchantOffers getOffers() {
    return visible == null ? super.getOffers() : visible;
  }

  @Override
  protected void rewardTradeXp(MerchantOffer o) {
    if (getTradingPlayer() != null) credit(getTradingPlayer(), 1);
    if (getTradingPlayer() instanceof ServerPlayer p) Journal.note(p, "traded");
    if (level() instanceof ServerLevel l) ExperienceOrb.award(l, position(), 2);
  }

  @Override
  public InteractionResult mobInteract(Player player, InteractionHand hand) {
    if (player.isSpectator() || !isAlive() || isTrading() || isBaby())
      return InteractionResult.PASS;
    if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
    if (home == null) settle(blockPosition());
    if (job() >= 8 && p.getItemInHand(hand).is(Guild.item("rail_pass"))) {
      var l = p.serverLevel();
      var at = home().north(16).above(3);
      if (p.isShiftKeyDown()
          && l.hasChunkAt(at.east())
          && l.getBlockState(at.east()).is(Industry.block(Industry.Kind.DEPOT))) at = at.east();
      var station = Transit.store(l, at, Industry.Kind.DEPOT);
      if (job() == 8
          && station != null
          && p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at)) < 49)
        Transit.dispatch(station, p);
      else if (job() == 10 && station != null) {
        Transit.dispatch(station, null);
        Industry.say(p, station.status);
      } else if (job() == 11) {
        var yard = Transit.store(l, home().offset(5, 0, -1), Industry.Kind.BUILDERS_YARD);
        if (yard != null) {
          Town.claim(yard, p);
          yard.wake(1);
          Industry.say(p, yard.status);
        }
      } else
        Industry.say(
            p,
            "Depot "
                + at.toShortString()
                + " • Freight in "
                + ((600 - l.getGameTime() % 600 + 19) / 20)
                + " s");
      return InteractionResult.CONSUME;
    }
    if (p.isShiftKeyDown()) {
      contract(p, hand);
      return InteractionResult.CONSUME;
    }
    var all = super.getOffers();
    long now = level().getGameTime();
    if (now >= restock) {
      all.forEach(MerchantOffer::resetUses);
      restock = now + 24000;
    }
    int trust = reputation(p), tier = trust >= 12 ? 3 : trust >= 5 ? 2 : 1;
    Town.price(p.serverLevel(), home(), all);
    visible = new MerchantOffers();
    visible.addAll(all.subList(0, Math.min(all.size(), 3 + tier)));
    setTradingPlayer(p);
    level().broadcastEntityEvent(this, (byte) 74);
    openTradingScreen(p, Component.translatable("descent.shop." + Guild.id(this), trust), tier);
    if (!(p.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu))
      setTradingPlayer(null);
    return InteractionResult.CONSUME;
  }

  private void contract(ServerPlayer p, InteractionHand hand) {
    var l = p.serverLevel();
    var data = record(p);
    if (job() == 4 || job() == 13) {
      if (l.getDifficulty() == Difficulty.PEACEFUL
          || l.getGameTime() < lastDefense
          || !l.getEntitiesOfClass(
                  Invader.class, new net.minecraft.world.phys.AABB(home()).inflate(22))
              .isEmpty()) {
        p.displayClientMessage(Component.translatable("descent.guard.wait"), true);
        return;
      }
      int spawned = 0;
      for (int i = -1; i <= 1; i++) {
        var mob = Guild.foe(home().getY() <= -1000 ? 2 : home().getY() < -500 ? 1 : 0).create(l);
        var at = home().offset(i * 2, 0, -12);
        mob.moveTo(at, 0, 0);
        if (!l.noCollision(mob) || !l.getBlockState(at.below()).isSolid()) continue;
        mob.defendAgainst(home(), getUUID(), p.getUUID());
        if (l.addFreshEntity(mob)) {
          mob.setTarget(p);
          spawned++;
        }
      }
      if (spawned > 0) {
        lastDefense = l.getGameTime() + 2400;
        data.putInt("Remaining", spawned);
      }
      p.displayClientMessage(Component.translatable("descent.defend", spawned), true);
      return;
    }
    var held = p.getItemInHand(hand);
    int j = job();
    if (j == 2
        && held.isDamaged()
        && held.getItem().isValidRepairItem(held, new ItemStack(Guild.item("deepsteel_ingot")))) {
      for (var stack : p.getInventory().items)
        if (stack.is(EMERALD) && stack.getCount() >= 2) {
          stack.consume(2, p);
          held.setDamageValue(Math.max(0, held.getDamageValue() - held.getMaxDamage() / 3));
          credit(p, 1);
          return;
        }
    }
    boolean repair = j == 1;
    var need =
        switch (j) {
          case 0 -> RAW_IRON;
          case 1 -> Guild.item("deepsteel_ingot");
          case 2 -> COPPER_INGOT;
          case 3 -> PAPER;
          case 6 -> REDSTONE;
          case 7 -> COAL;
          case 8 -> PAPER;
          case 9 -> RAIL;
          case 10 -> BREAD;
          case 11 -> STONE_BRICKS;
          case 12 -> COPPER_INGOT;
          default -> Guild.item("rime_shard");
        };
    int count = new int[] {8, 1, 12, 16, 0, 4, 16, 16, 12, 8, 6, 16, 12, 0}[j];
    if (l.getGameTime() < data.getLong("Ready" + j)) {
      p.displayClientMessage(Component.translatable("descent.contract.wait"), true);
      return;
    }
    if (!held.is(need) || held.getCount() < count) {
      p.displayClientMessage(
          Component.translatable(
              repair ? "descent.repair" : "descent.contract",
              count,
              need.getDescription(),
              reputation(p)),
          true);
      return;
    }
    if (repair && !Settlement.restore(l, home())) {
      p.displayClientMessage(Component.translatable("descent.repaired"), true);
      return;
    }
    held.consume(count, p);
    data.putLong("Ready" + j, l.getGameTime() + 24000);
    p.getInventory().placeItemBackInInventory(new ItemStack(EMERALD, repair ? 6 : 3));
    credit(p, repair ? 7 : 4);
  }

  public void victory(ServerPlayer p) {
    var d = record(p);
    int n = d.getInt("Remaining");
    if (n <= 0) return;
    d.putInt("Remaining", n - 1);
    if (n == 1) {
      credit(p, 8);
      p.getInventory().placeItemBackInInventory(new ItemStack(Guild.item("machine_plate"), 2));
    }
  }

  private void deal(Item pay, int amount, Item sell, int qty, int stock) {
    offers.add(new MerchantOffer(new ItemCost(pay, amount), new ItemStack(sell, qty), stock, 1, 0));
  }

  private void sell(int price, Item result, int qty) {
    deal(EMERALD, price, result, qty, 8);
  }

  @Override
  protected void updateTrades() {
    switch (job()) {
      case 0 -> {
        deal(COAL, 12, EMERALD, 1, 16);
        sell(1, TORCH, 24);
        sell(3, IRON_PICKAXE, 1);
        sell(3, RAW_COPPER, 9);
        sell(6, TNT, 2);
        sell(16, DIAMOND_PICKAXE, 1);
      }
      case 1 -> {
        deal(REDSTONE, 12, EMERALD, 1, 16);
        sell(4, Guild.item("lift_station"), 2);
        sell(5, Guild.item("lift_panel"), 1);
        sell(7, Guild.item("freight_dock"), 1);
        sell(4, Guild.create ? Guild.item("create:shaft") : PISTON, 4);
        sell(10, Guild.create ? Guild.item("lift_winch") : OBSERVER, 1);
      }
      case 2 -> {
        deal(RAW_GOLD, 5, EMERALD, 2, 12);
        sell(3, IRON_AXE, 1);
        sell(5, IRON_CHESTPLATE, 1);
        sell(6, GRINDSTONE, 1);
        sell(12, ANVIL, 1);
        sell(18, Guild.item("deepsteel_ingot"), 1);
      }
      case 3 -> {
        deal(PAPER, 18, EMERALD, 1, 12);
        sell(2, MAP, 1);
        sell(4, COMPASS, 1);
        sell(6, Guild.item("survey_chart"), 1);
        sell(8, SPYGLASS, 1);
        sell(18, RECOVERY_COMPASS, 1);
      }
      case 4 -> {
        deal(FLINT, 10, EMERALD, 1, 12);
        sell(1, BREAD, 5);
        sell(2, ARROW, 16);
        sell(4, SHIELD, 1);
        sell(8, CROSSBOW, 1);
        sell(14, GOLDEN_APPLE, 1);
      }
      case 6 -> {
        deal(IRON_INGOT, 8, EMERALD, 1, 12);
        sell(2, Guild.item("roller_belt"), 4);
        sell(3, Guild.item("landing_gate"), 2);
        sell(6, Guild.item("waybill"), 1);
        sell(14, Guild.item("workshop"), 1);
        sell(18, Guild.item("drill_rig"), 1);
      }
      case 7 -> {
        deal(RAW_IRON, 10, EMERALD, 2, 12);
        sell(1, Guild.item("shaft_brace"), 8);
        sell(4, Guild.item("lift_station"), 3);
        sell(8, Guild.item("ore_scanner"), 1);
        sell(12, Guild.item("machine_plate"), 1);
        sell(36, Guild.item("tunnel_borer"), 1);
      }
      case 8, 9, 10, 11, 12, 13 -> {
        int n = job() - 8;
        deal(
            new Item[] {PAPER, RAIL, BREAD, STONE_BRICKS, COPPER_INGOT, FLINT}[n],
            8,
            EMERALD,
            1,
            12);
        String[][] stock = {
          {"rail_pass", "minecraft:rail", "call_button", "depot", "rail_switch"},
          {"rail_signal", "rail_switch", "depot", "track_layer", "gearbox_upgrade"},
          {"roller_belt", "waybill", "warehouse", "freight_dock", "freight_platform"},
          {"shaft_brace", "tunnel_lamp", "landing_gate", "builders_yard", "lift_panel"},
          {"machine_plate", "crusher", "industrial_smelter", "gearbox_upgrade", "horizontal_borer"},
          {
            "minecraft:arrow",
            "minecraft:shield",
            "minecraft:iron_sword",
            "minecraft:crossbow",
            "minecraft:golden_apple"
          }
        };
        for (int i = 0; i < 5; i++)
          sell(
              new int[] {2, 5, 8, 14, 28}[i],
              Guild.item(stock[n][i]),
              n == 0 && i == 1 || n == 3 && i == 0 ? 8 : 1);
      }
      case 5 -> {
        deal(QUARTZ, 10, EMERALD, 2, 12);
        sell(2, GLOWSTONE, 3);
        sell(4, ENDER_PEARL, 1);
        sell(6, FIRE_CHARGE, 4);
        sell(10, Guild.item("ghostglass_shard"), 1);
        sell(18, Guild.item("sunheart_shard"), 1);
      }
    }
  }
}
