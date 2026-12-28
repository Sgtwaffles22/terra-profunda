package descent;

import descent.LiftNetwork.Action;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Physical car. The landing and the freight inventory stay in the station column. */
public final class Lift extends Display.BlockDisplay {
  private static final EntityDataAccessor<Integer> FLAGS =
      SynchedEntityData.defineId(Lift.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Optional<UUID>> SECOND =
      SynchedEntityData.defineId(Lift.class, EntityDataSerializers.OPTIONAL_UUID);
  private static final int WIDE = 4, LOAD = 8, OPEN = 16, RUN = 32;
  private static final double HEIGHT = .25;
  private BlockPos start, end;
  private boolean arrived, powered;
  private int wait, stalled;
  private double velocity;
  private Action action = Action.RIDE;
  private ItemStack shipment = ItemStack.EMPTY;

  public Lift(EntityType<?> type, Level l) {
    super(type, l);
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder data) {
    super.defineSynchedData(data);
    data.define(FLAGS, 0);
    data.define(SECOND, Optional.empty());
  }

  private boolean flag(int bit) {
    return (entityData.get(FLAGS) & bit) != 0;
  }

  public boolean wide() {
    return flag(WIDE);
  }

  public boolean freight() {
    return flag(LOAD);
  }

  public boolean open() {
    return flag(OPEN);
  }

  public boolean running() {
    return flag(RUN);
  }

  public Direction facing() {
    return Direction.from2DDataValue(entityData.get(FLAGS) & 3);
  }

  private Direction right() {
    return facing().getClockWise();
  }

  private void state(int bits) {
    entityData.set(FLAGS, (entityData.get(FLAGS) & 15) | bits);
  }

  @Override
  public AABB getBoundingBoxForCulling() {
    return getBoundingBox().inflate(1, 0, 1).expandTowards(0, 2.2, 0);
  }

  private static boolean clear(Level l, BlockPos p) {
    return !l.isOutsideBuildHeight(p) && l.getBlockState(p).isAir();
  }

  private static boolean safe(Level l, BlockPos p) {
    return l.getWorldBorder().isWithinBounds(p)
        && l.hasChunkAt(p)
        && l.getBlockState(p).is(Descent.STATION.get())
        && clear(l, p.above())
        && clear(l, p.above(2));
  }

  private static boolean eligible(ServerPlayer p, BlockPos floor) {
    return !p.isPassenger()
        && !p.isVehicle()
        && p.isAlive()
        && !p.isSpectator()
        && !p.isShiftKeyDown()
        && p.getBbHeight() <= 2
        && p.getBbWidth() <= .98
        && p.blockPosition().equals(floor.above());
  }

  public static void tell(ServerPlayer p, String error) {
    if (error != null)
      p.displayClientMessage(Component.translatable("descent.lift." + error), true);
  }

  static List<BlockPos> stops(ServerLevel l, BlockPos floor) {
    var state = l.getBlockState(floor);
    var list = new ArrayList<BlockPos>();
    var cursor = floor.mutable();
    for (int y = l.getMaxBuildHeight() - 1; y >= l.getMinBuildHeight(); y--) {
      cursor.setY(y);
      if (l.getBlockState(cursor) == state) list.add(cursor.immutable());
    }
    return list;
  }

  static String call(ServerLevel l, BlockPos floor) {
    var origin =
        stops(l, floor).stream()
            .filter(s -> !s.equals(floor))
            .min(Comparator.comparingInt(s -> Math.abs(s.getY() - floor.getY())))
            .orElse(null);
    return origin == null ? "missing" : dispatch(l, origin, floor, null, Action.CALL);
  }

  private static List<Lift> cars(ServerLevel l, BlockPos shaft) {
    return l.getEntitiesOfClass(
        Lift.class,
        new AABB(shaft.atY(l.getMinBuildHeight()))
            .expandTowards(0, l.getHeight(), 0)
            .inflate(1, 0, 1),
        car ->
            car.isAlive()
                && (sameLane(car.blockPosition(), shaft)
                    || car.wide() && sameLane(car.blockPosition().relative(car.right()), shaft)));
  }

  private static boolean sameLane(BlockPos a, BlockPos b) {
    return a.getX() == b.getX() && a.getZ() == b.getZ();
  }

  public static String board(ServerPlayer p, BlockPos floor, int step) {
    var l = p.serverLevel();
    if (Math.abs(step) != 1 || !eligible(p, floor) || !safe(l, floor)) return "stand";
    var state = l.getBlockState(floor);
    var shaft = floor.relative(state.getValue(LiftStation.FACING));
    for (var car : cars(l, shaft)) {
      if (car.wide()
          && car.open()
          && !car.arrived
          && car.start != null
          && car.getBlockY() == car.start.getY()
          && car.start.relative(car.right()).equals(floor)
          && car.getPassengers().size() == 1) {
        car.entityData.set(SECOND, Optional.of(p.getUUID()));
        if (!p.startRiding(car, true)) return "busy";
        car.positionRider(p);
        car.wait = 1;
        return null;
      }
    }
    var cursor = floor.mutable();
    do {
      cursor.move(0, step, 0);
      if (l.isOutsideBuildHeight(cursor)) return "missing";
    } while (l.getBlockState(cursor) != state);
    return dispatch(l, floor, cursor.immutable(), p, Action.RIDE);
  }

  private static boolean occupied(Level l, BlockPos stop) {
    return !l.getEntitiesOfClass(
            LivingEntity.class, new AABB(stop.above()).expandTowards(0, 1, 0), Entity::isAlive)
        .isEmpty();
  }

  private static FreightDock.Store dock(Level l, BlockPos floor, Direction side) {
    var pos = floor.relative(side.getOpposite());
    return l.hasChunkAt(pos) && l.getBlockEntity(pos) instanceof FreightDock.Store store
        ? store
        : null;
  }

  /** Revalidate both endpoints on the server, even when selected from an outdated screen. */
  public static String dispatch(
      ServerLevel l, BlockPos from, BlockPos to, ServerPlayer p, Action mode) {
    boolean pair = mode == Action.PAIR, ride = pair || mode == Action.RIDE;
    if (!sameLane(from, to)
        || Math.abs(from.getY() - to.getY()) < 3
        || !safe(l, from)
        || !safe(l, to)
        || l.getBlockState(from) != l.getBlockState(to)) return "blocked";
    if (ride && (p == null || !eligible(p, from))) return "stand";
    if (p != null && (!l.mayInteract(p, from) || !l.mayInteract(p, to))) return "blocked";
    var state = l.getBlockState(from);
    var dir = state.getValue(LiftStation.FACING);
    var shaft = from.relative(dir);
    int low = Math.min(from.getY(), to.getY()), high = Math.max(from.getY(), to.getY());
    List<Lift> parked = new ArrayList<>();
    for (int i = 0; i <= (pair ? 1 : 0); i++) {
      var a = from.relative(dir.getClockWise(), i);
      var b = a.atY(to.getY());
      var column = a.relative(dir);
      if (!safe(l, a) || !safe(l, b) || l.getBlockState(a) != state || l.getBlockState(b) != state)
        return "pair";
      if (!l.getWorldBorder().isWithinBounds(column) || !l.hasChunkAt(column)) return "blocked";
      if (ride && occupied(l, b)) return "busy";
      var cursor = column.mutable();
      for (int y = low; y <= high + 2; y++) if (!clear(l, cursor.setY(y))) return "blocked";
      var path = new AABB(column.atY(low)).expandTowards(0, high - low + 2, 0);
      if (!l.getEntitiesOfClass(LivingEntity.class, path, Entity::isAlive).isEmpty()) return "busy";
      for (var car : cars(l, column)) {
        if (!car.arrived || car.action != Action.CALL) return "busy";
        parked.add(car);
      }
    }
    float rpm = LiftWorks.rpm(l, from);
    if (rpm == 0) return "power";
    var car = new Lift(Descent.LIFT.get(), l);
    if (mode == Action.FREIGHT) {
      var a = dock(l, from, dir);
      var b = dock(l, to, dir);
      if (a == null || b == null) return "dock";
      var stack = a.items.getStackInSlot(0);
      if (stack.isEmpty()) return "empty";
      if (!b.items.insertItem(0, stack, true).isEmpty()) return "full";
      car.shipment = stack.copy();
    }
    car.action = mode;
    car.start = from.immutable();
    car.end = to.immutable();
    car.powered = rpm > 0;
    car.wait = pair ? 100 : 0;
    car.entityData.set(
        FLAGS,
        dir.get2DDataValue() | (pair ? WIDE | OPEN : RUN) | (mode == Action.FREIGHT ? LOAD : 0));
    car.setPos(shaft.getX() + .5, from.getY() + 1 - HEIGHT, shaft.getZ() + .5);
    var tag = new CompoundTag();
    tag.put("block_state", NbtUtils.writeBlockState(state));
    tag.putInt("teleport_duration", 2);
    car.configure(tag);
    if (!l.addFreshEntity(car)) return "busy";
    if (ride) {
      if (!p.startRiding(car, true)) {
        car.discard();
        return "busy";
      }
      car.positionRider(p);
    }
    parked.forEach(Entity::discard);
    l.playSound(null, from, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, .6f, 1.2f);
    return null;
  }

  private void configure(CompoundTag tag) {
    super.readAdditionalSaveData(tag);
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag tag) {
    super.addAdditionalSaveData(tag);
    if (start == null || end == null) return;
    tag.putLong("From", start.asLong());
    tag.putLong("To", end.asLong());
    tag.putString("Trip", action.name());
    tag.putInt("Flags", entityData.get(FLAGS));
    tag.putInt("Wait", wait);
    tag.putBoolean("Arrived", arrived);
    tag.putBoolean("Powered", powered);
    entityData.get(SECOND).ifPresent(id -> tag.putUUID("Partner", id));
    if (!shipment.isEmpty()) tag.put("Shipment", shipment.save(registryAccess()));
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag tag) {
    super.readAdditionalSaveData(tag);
    if (!tag.contains("From") || !tag.contains("To")) return;
    start = BlockPos.of(tag.getLong("From"));
    end = BlockPos.of(tag.getLong("To"));
    if (tag.contains("Trip")) action = Action.valueOf(tag.getString("Trip"));
    int defaultDirection =
        Direction.getNearest(
                (float) (getX() - start.getX() - .5), 0f, (float) (getZ() - start.getZ() - .5))
            .get2DDataValue();
    entityData.set(
        FLAGS, tag.contains("Flags") ? tag.getInt("Flags") : Math.max(0, defaultDirection));
    wait = tag.getInt("Wait");
    arrived = tag.getBoolean("Arrived");
    powered = tag.getBoolean("Powered");
    if (tag.hasUUID("Partner")) entityData.set(SECOND, Optional.of(tag.getUUID("Partner")));
    if (tag.contains("Shipment"))
      shipment = ItemStack.parseOptional(registryAccess(), tag.getCompound("Shipment"));
  }

  private boolean partner(Entity rider) {
    return wide() && rider.getUUID().equals(entityData.get(SECOND).orElse(null));
  }

  @Override
  public Vec3 getPassengerRidingPosition(Entity rider) {
    var side = right();
    int offset = partner(rider) ? 1 : 0;
    return position()
        .add(side.getStepX() * offset, HEIGHT, side.getStepZ() * offset)
        .add(rider.getVehicleAttachmentPoint(this));
  }

  @Override
  public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
    if (start != null && end != null) {
      var landing = arrived ? end : start;
      if (partner(rider)) landing = landing.relative(right());
      if (safe(level(), landing) && !occupied(level(), landing))
        return Vec3.atBottomCenterOf(landing.above());
      for (int dy = 1; dy < level().getHeight(); dy++)
        for (int sign : new int[] {1, -1}) {
          var alt = landing.above(sign * dy);
          if (safe(level(), alt) && !occupied(level(), alt))
            return Vec3.atBottomCenterOf(alt.above());
        }
      rider.addEffect(
          new net.minecraft.world.effect.MobEffectInstance(
              net.minecraft.world.effect.MobEffects.SLOW_FALLING, 12000));
    }
    return position().add(0, HEIGHT, 0);
  }

  private boolean blocked(double next) {
    for (int i = 0; i <= (wide() ? 1 : 0); i++) {
      var a = start.relative(right(), i);
      var b = a.atY(end.getY());
      if (!safe(level(), a)
          || !safe(level(), b)
          || level().getBlockState(a) != level().getBlockState(b)
          || level().getBlockState(a).getValue(LiftStation.FACING) != facing()) return true;
      var shaft = a.relative(facing());
      for (int y = (int) Math.floor(next); y < next + HEIGHT + 2; y++)
        if (!clear(level(), shaft.atY(y))) return true;
    }
    return false;
  }

  // Only the source owns items during transit. Commit a matching stack in one server tick.
  private boolean deliver() {
    var a = dock(level(), start, facing());
    var b = dock(level(), end, facing());
    if (a == null
        || b == null
        || shipment.isEmpty()
        || !ItemStack.matches(shipment, a.items.getStackInSlot(0))
        || !b.items.insertItem(0, shipment, true).isEmpty()) return false;
    var removed = a.items.extractItem(0, shipment.getCount(), false);
    var rest = b.items.insertItem(0, removed, false);
    if (!rest.isEmpty()) {
      var excess = a.items.insertItem(0, rest, false);
      if (!excess.isEmpty()) spawnAtLocation(excess);
      return false;
    }
    return true;
  }

  private float travel = 1, previous = 1;

  public float doors(float partial) {
    return previous + (travel - previous) * partial;
  }

  @Override
  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel l)) {
      previous = travel;
      travel = Math.clamp(travel + (open() ? .17f : -.17f), 0, 1);
      return;
    }
    boolean passenger = action == Action.RIDE || action == Action.PAIR;
    if (start == null || end == null || (passenger && !isVehicle())) {
      discard();
      return;
    }
    if (arrived) {
      if (--wait <= 0 || wait % 10 == 0 && blocked(getY())) discard();
      return;
    }
    double remaining = end.getY() + 1 - HEIGHT - getY();
    float rpm = powered ? LiftWorks.rpm(l, start) : -1;
    boolean atStop = Math.abs(remaining) < 1e-6;
    boolean hold = powered && rpm <= 0 && !atStop;
    for (var rider : getPassengers()) {
      rider.fallDistance = 0;
      if (rider instanceof ServerPlayer p && tickCount % 10 == 0) {
        if (hold) tell(p, "stall");
        else if (wait > 0 && wide() && open() && !atStop)
          p.displayClientMessage(
              Component.translatable("descent.lift.wait", (wait + 19) / 20), true);
        else
          p.displayClientMessage(
              Component.translatable(
                  "descent.lift.progress", remaining > 0 ? "▲" : "▼", getBlockY(), end.getY()),
              true);
      }
    }
    if (wait > 0) {
      wait--;
      return;
    }
    if (hold && ++stalled <= 200) {
      velocity = 0;
      state(0);
      return;
    }
    if (!hold) stalled = 0;
    if (open() && !atStop) {
      state(0);
      wait = 6;
      return;
    }
    if (!running() && !atStop) state(RUN);
    double limit = powered ? Math.clamp(rpm / 128., .08, 1.) : .6;
    velocity = Math.min(limit, velocity == 0 ? .16 : velocity + .04);
    double speed = Math.min(velocity, .12 + Math.abs(remaining) * .2);
    double next = getY() + Math.clamp(remaining, -speed, speed);
    boolean abort = hold || blocked(next);
    boolean finish = Math.abs(remaining) <= speed;
    if (!abort && tickCount % 3 == 0) {
      var area =
          new AABB(
              getX() - .48,
              Math.min(getY(), next),
              getZ() - .48,
              getX() + .48,
              Math.max(getY(), next) + 2.25,
              getZ() + .48);
      if (wide()) area = area.expandTowards(right().getStepX(), 0, right().getStepZ());
      abort =
          !l.getEntitiesOfClass(
                  LivingEntity.class,
                  area,
                  e -> e.isAlive() && !e.isSpectator() && !hasPassenger(e))
              .isEmpty();
    }
    if (!abort && finish && passenger)
      abort = occupied(l, end) || (wide() && occupied(l, end.relative(right())));
    if (!abort) {
      setPos(getX(), next, getZ());
      for (var rider : getPassengers()) positionRider(rider);
      if (!finish) return;
      // Keep the car at the floor while its gates open. Check the landing again on exit.
      if (action != Action.CALL && !open()) {
        state(OPEN);
        wait = 6;
        return;
      }
      if (freight()) abort = !deliver();
    }
    arrived = !abort;
    state(OPEN);
    for (var e : getPassengers())
      if (e instanceof ServerPlayer rider) {
        if (abort) tell(rider, "blocked");
        rider.stopRiding();
        if (!rider.isPassenger())
          rider.connection.teleport(
              rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), rider.getXRot());
      }
    var landing = abort ? start : end;
    l.playSound(
        null,
        landing,
        SoundEvents.NOTE_BLOCK_CHIME.value(),
        SoundSource.BLOCKS,
        .65f,
        abort ? .65f : 1.35f);
    LiftPanel.flash(l, landing.relative(facing().getOpposite()).above());
    if (action == Action.CALL && arrived) wait = 400;
    else discard();
  }
}
