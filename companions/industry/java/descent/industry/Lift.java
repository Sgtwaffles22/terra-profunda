package descent.industry;

import descent.*;
import descent.api.Links;
import descent.industry.LiftNetwork.Action;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Physical car. The landing and the freight inventory stay in the station column. */
public final class Lift extends Display.BlockDisplay {
  private static final EntityDataAccessor<Integer> FLAGS =
      SynchedEntityData.defineId(Lift.class, EntityDataSerializers.INT);
  private static final EntityDataAccessor<Optional<UUID>> SECOND =
      SynchedEntityData.defineId(Lift.class, EntityDataSerializers.OPTIONAL_UUID);
  private static final EntityDataAccessor<Optional<UUID>> THIRD =
      SynchedEntityData.defineId(Lift.class, EntityDataSerializers.OPTIONAL_UUID);
  private static final EntityDataAccessor<Integer> PAINT =
      SynchedEntityData.defineId(Lift.class, EntityDataSerializers.INT);
  private static final int TRIPLE = 64, FAST = 128, BRAKED = 256;

  private List<ItemStack> pallets;
  private int pace, ramp;

  private static int span(Action a) {
    return switch (a) {
      case CABIN3, BULK3 -> 3;
      case CABIN5, BULK5 -> 5;
      default -> 1;
    };
  }

  public int span() {
    return flag(1024) ? 5 : flag(512) ? 3 : 1;
  }

  private boolean covers(BlockPos pos) {
    var offset = pos.subtract(blockPosition());
    var d = facing();
    int ahead = offset.getX() * d.getStepX() + offset.getZ() * d.getStepZ();
    int across = offset.getX() * right().getStepX() + offset.getZ() * right().getStepZ();
    return ahead >= 0 && ahead < span() && Math.abs(across) <= span() / 2;
  }

  private static boolean square(
      Level l, BlockPos front, Direction d, int span, int low, int high, boolean checkCars) {
    if (low < l.getMinBuildHeight() || high >= l.getMaxBuildHeight()) return false;
    // One shaft-wide lookup instead of a full-height entity query per column.
    if (checkCars) {
      var area =
          room(
              new AABB(front.atY(l.getMinBuildHeight())).expandTowards(0, l.getHeight(), 0),
              d,
              span);
      if (!l.getEntitiesOfClass(
              Lift.class,
              area.inflate(5, 0, 5),
              car -> {
                if (!car.isAlive()
                    || car.arrived
                        && car.action == Action.CALL
                        && sameLane(front, car.blockPosition())) return false;
                var footprint = room(new AABB(car.blockPosition()), car.facing(), car.span());
                return area.intersects(
                    footprint.expandTowards(
                        (car.lanes() - 1) * car.right().getStepX(),
                        0,
                        (car.lanes() - 1) * car.right().getStepZ()));
              })
          .isEmpty()) return false;
    }
    for (int i = -span / 2; i <= span / 2; i++)
      for (int j = 0; j < span; j++) {
        var column = front.relative(d, j).relative(d.getClockWise(), i);
        if (!l.hasChunkAt(column) || !l.getWorldBorder().isWithinBounds(column)) return false;
        var pos = column.mutable();
        var chunk = l.getChunkAt(pos);
        for (int y = low; y <= high; y++) {
          pos.setY(y);
          var state = chunk.getBlockState(pos);
          if (!state.isAir() && !(i == 0 && j == 0 && state.getBlock() instanceof LandingGate))
            return false;
          if (chunk.getSection(l.getSectionIndex(y)).hasOnlyAir()) y |= 15;
        }
      }
    return true;
  }

  private static AABB room(AABB box, Direction facing, int n) {
    var right = facing.getClockWise();
    return box.inflate(
            Math.abs(right.getStepX()) * (n / 2), 0, Math.abs(right.getStepZ()) * (n / 2))
        .expandTowards(facing.getStepX() * (n - 1), 0, facing.getStepZ() * (n - 1));
  }

  public boolean braked() {
    return flag(BRAKED);
  }

  public int lanes() {
    return flag(TRIPLE) ? 3 : wide() ? 2 : 1;
  }

  public int paint() {
    return entityData.get(PAINT);
  }

  public boolean express() {
    return flag(FAST);
  }

  private static int width(Action a) {
    return a == Action.CREW ? 3 : a == Action.PAIR ? 2 : 1;
  }

  private static final int WIDE = 4, LOAD = 8, OPEN = 16, RUN = 32;
  private static final double HEIGHT = .25;
  private BlockPos start, end;
  private boolean arrived, powered;
  private int wait, stalled;
  private double velocity;
  private double lastRideHeight = Double.NaN;
  private Action action = Action.RIDE;
  private ItemStack shipment = ItemStack.EMPTY;

  public Lift(EntityType<?> type, Level l) {
    super(type, l);
  }

  @Override
  protected void defineSynchedData(SynchedEntityData.Builder data) {
    super.defineSynchedData(data);
    data.define(FLAGS, 0);
    data.define(THIRD, Optional.empty());
    data.define(PAINT, -1);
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
    entityData.set(FLAGS, (entityData.get(FLAGS) & ~(OPEN | RUN)) | bits);
  }

  @Override
  public AABB getBoundingBoxForCulling() {
    return room(getBoundingBox(), facing(), span()).inflate(2, 0, 2).expandTowards(0, 2.2, 0);
  }

  private static boolean clear(Level l, BlockPos p) {
    return !l.isOutsideBuildHeight(p) && l.getBlockState(p).isAir();
  }

  private static boolean lane(Level l, BlockPos pos) {
    return clear(l, pos) || l.getBlockState(pos).getBlock() instanceof LandingGate;
  }

  private static boolean safe(Level l, BlockPos p) {
    return l.getWorldBorder().isWithinBounds(p)
        && l.hasChunkAt(p)
        && l.getBlockState(p).is(IndustryMod.STATION.get())
        && (clear(l, p.above())
            || l.getBlockState(p.above()).is(net.minecraft.world.level.block.Blocks.RAIL))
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
    var sections = l.getChunkAt(floor).getSections();
    for (int i = sections.length - 1; i >= 0; i--) {
      var section = sections[i];
      if (section.hasOnlyAir() || !section.maybeHas(s -> s == state)) continue;
      for (int y = 15; y >= 0; y--)
        if (section.getBlockState(floor.getX() & 15, y, floor.getZ() & 15) == state)
          list.add(floor.atY(l.getMinBuildHeight() + 16 * i + y));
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
            .inflate(5, 0, 5),
        car ->
            car.isAlive()
                && (car.covers(shaft)
                    || sameLane(car.blockPosition(), shaft)
                    || car.wide() && sameLane(car.blockPosition().relative(car.right()), shaft)
                    || car.lanes() == 3
                        && sameLane(car.blockPosition().relative(car.right(), 2), shaft)));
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
      if (!car.wide()
          || !car.open()
          || car.arrived
          || car.start == null
          || car.getBlockY() != car.start.getY()) continue;
      for (int seat = 1; seat < car.lanes(); seat++) {
        var slot = seat == 1 ? SECOND : THIRD;
        if (car.start.relative(car.right(), seat).equals(floor)
            && car.entityData.get(slot).isEmpty()) {
          car.entityData.set(slot, Optional.of(p.getUUID()));
          if (!p.startRiding(car, true)) {
            car.entityData.set(slot, Optional.empty());
            return "busy";
          }
          car.positionRider(p);
          if (car.getPassengers().size() == car.lanes()) car.wait = 1;
          return null;
        }
      }
    }
    var all = stops(l, floor);
    int index = all.indexOf(floor) - Integer.signum(step);
    return index < 0 || index >= all.size()
        ? "missing"
        : dispatch(l, floor, all.get(index), p, Action.RIDE);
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
    int size = width(mode);
    boolean pair = size > 1,
        ride =
            pair
                || mode == Action.RIDE
                || mode == Action.EXPRESS
                || mode == Action.CABIN3
                || mode == Action.CABIN5;
    int n = span(mode);
    boolean bulk = mode == Action.BULK3 || mode == Action.BULK5;
    AbstractMinecart cart = null;
    if (mode == Action.CART) {
      if (p == null || !l.hasChunkAt(from) || !l.hasChunkAt(to) || !Gates.active(l))
        return "blocked";
      var carts =
          l.getEntitiesOfClass(
              AbstractMinecart.class,
              new AABB(from.above()),
              e -> e.isAlive() && !e.isVehicle() && !e.isPassenger());
      if (carts.size() != 1
          || !l.getEntitiesOfClass(
                  Entity.class,
                  new AABB(to.above()),
                  e -> e instanceof AbstractMinecart || e instanceof LivingEntity)
              .isEmpty()) return "cart";
      cart = carts.getFirst();
    }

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
    for (int i = 0; i < size; i++) {
      var a = from.relative(dir.getClockWise(), i);
      var b = a.atY(to.getY());
      var column = a.relative(dir);
      if (!safe(l, a) || !safe(l, b) || l.getBlockState(a) != state || l.getBlockState(b) != state)
        return "pair";
      if (p != null && (!l.mayInteract(p, a) || !l.mayInteract(p, b))) return "blocked";
      if (!l.getWorldBorder().isWithinBounds(column) || !l.hasChunkAt(column)) return "blocked";
      if (ride && occupied(l, b)) return "busy";
      var cursor = column.mutable();
      for (int y = low; y <= high + 2; y++) if (!lane(l, cursor.setY(y))) return "blocked";
      var path = new AABB(column.atY(low)).expandTowards(0, high - low + 2, 0);
      if (!l.getEntitiesOfClass(LivingEntity.class, path, Entity::isAlive).isEmpty()) return "busy";
      for (var car : cars(l, column)) {
        if (!car.arrived || car.action != Action.CALL) return "busy";
        parked.add(car);
      }
    }
    if (n > 1
        && (!square(l, shaft, dir, n, low, high + 2, true)
            || !l.getEntitiesOfClass(
                    LivingEntity.class,
                    room(new AABB(shaft.atY(low)).expandTowards(0, high - low + 2, 0), dir, n),
                    Entity::isAlive)
                .isEmpty())) return "blocked";
    float rpm = LiftWorks.rpm(l, from);
    if (bulk && IndustryMod.CREATE && rpm <= 0) return "power";
    if (rpm == 0) return "power";
    var car = new Lift(IndustryMod.LIFT.get(), l);
    if (mode == Action.FREIGHT) {
      var a = dock(l, from, dir);
      var b = dock(l, to, dir);
      if (a == null || b == null) return "dock";
      var stack = a.items.getStackInSlot(0);
      if (stack.isEmpty()) return "empty";
      if (!b.items.insertItem(0, stack, true).isEmpty()) return "full";
      car.shipment = stack.copy();
    }
    if (bulk) {
      var source =
          Transit.store(l, from.relative(dir.getOpposite()), Industry.Kind.FREIGHT_PLATFORM);
      var dest = Transit.store(l, to.relative(dir.getOpposite()), Industry.Kind.FREIGHT_PLATFORM);
      if (source == null || dest == null) return "platform";
      car.pallets = Transit.snapshot(source);
      if (!Transit.transfer(source, dest, car.pallets, false)) return "platform";
    }
    car.action = mode;
    car.start = from.immutable();
    car.end = to.immutable();
    car.powered = rpm > 0;
    car.wait = pair ? 100 : 0;
    var panel = from.relative(dir.getOpposite()).above();
    if (l.hasChunkAt(panel) && l.getBlockEntity(panel) instanceof LiftPanel.Sign sign) {
      car.entityData.set(PAINT, sign.tint());
      car.pace = sign.pace;
      car.ramp = sign.ramp;
    }
    car.entityData.set(
        FLAGS,
        (n == 5 ? 1024 : n == 3 ? 512 : 0)
            | (size == 3 ? TRIPLE : 0)
            | (mode == Action.EXPRESS ? FAST : 0)
            | dir.get2DDataValue()
            | (pair ? WIDE | OPEN : RUN)
            | (mode == Action.FREIGHT || bulk ? LOAD : 0));
    car.setPos(shaft.getX() + .5, from.getY() + 1 - HEIGHT, shaft.getZ() + .5);
    var tag = new CompoundTag();
    tag.put("block_state", NbtUtils.writeBlockState(state));
    tag.putInt("teleport_duration", 2);
    car.configure(tag);
    if (!l.addFreshEntity(car)) return "busy";
    LandingGate.open(l, from, dir, size);
    if (cart != null) {
      cart.setDeltaMovement(Vec3.ZERO);
      if (!cart.startRiding(car, true)) {
        car.discard();
        return "busy";
      }
      car.positionRider(cart);
    }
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
    tag.putInt("Pace", pace);
    tag.putInt("Ramp", ramp);
    if (pallets != null) {
      var cargo = new ListTag();
      for (var s : pallets) cargo.add(s.saveOptional(registryAccess()));
      tag.put("Pallets", cargo);
    }
    tag.putLong("From", start.asLong());
    tag.putLong("To", end.asLong());
    tag.putString("Trip", action.name());
    tag.putInt("Flags", entityData.get(FLAGS));
    tag.putInt("Wait", wait);
    tag.putInt("Paint", paint());
    entityData.get(THIRD).ifPresent(id -> tag.putUUID("Third", id));
    tag.putBoolean("Arrived", arrived);
    tag.putBoolean("Powered", powered);
    entityData.get(SECOND).ifPresent(id -> tag.putUUID("Partner", id));
    if (!shipment.isEmpty()) tag.put("Shipment", shipment.save(registryAccess()));
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag tag) {
    super.readAdditionalSaveData(tag);
    if (!tag.contains("From") || !tag.contains("To")) return;
    pace = tag.getInt("Pace");
    ramp = tag.getInt("Ramp");
    if (tag.contains("Pallets")) {
      pallets = new ArrayList<>();
      for (var e : tag.getList("Pallets", Tag.TAG_COMPOUND))
        pallets.add(ItemStack.parseOptional(registryAccess(), (CompoundTag) e));
    }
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
    entityData.set(PAINT, tag.contains("Paint") ? tag.getInt("Paint") : -1);
    if (tag.hasUUID("Third")) entityData.set(THIRD, Optional.of(tag.getUUID("Third")));
    arrived = tag.getBoolean("Arrived");
    powered = tag.getBoolean("Powered");
    if (tag.hasUUID("Partner")) entityData.set(SECOND, Optional.of(tag.getUUID("Partner")));
    if (tag.contains("Shipment"))
      shipment = ItemStack.parseOptional(registryAccess(), tag.getCompound("Shipment"));
  }

  private int seat(Entity rider) {
    return !wide()
        ? 0
        : rider.getUUID().equals(entityData.get(SECOND).orElse(null))
            ? 1
            : rider.getUUID().equals(entityData.get(THIRD).orElse(null)) ? 2 : 0;
  }

  @Override
  public Vec3 getPassengerRidingPosition(Entity rider) {
    var side = right();
    int offset = seat(rider);
    return position()
        .add(side.getStepX() * offset, HEIGHT, side.getStepZ() * offset)
        .add(rider.getVehicleAttachmentPoint(this));
  }

  @Override
  public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
    if (start != null && end != null) {
      var landing = arrived ? end : start;
      landing = landing.relative(right(), seat(rider));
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
    if (span() > 1
        && !square(
            level(),
            start.relative(facing()),
            facing(),
            span(),
            (int) Math.floor(Math.min(next, getY())),
            (int) Math.ceil(Math.max(next, getY()) + HEIGHT + 2) - 1,
            false)) return true;
    for (int i = 0; i < lanes(); i++) {
      var a = start.relative(right(), i);
      var b = a.atY(end.getY());
      if (!safe(level(), a)
          || !safe(level(), b)
          || level().getBlockState(a) != level().getBlockState(b)
          || level().getBlockState(a).getValue(LiftStation.FACING) != facing()) return true;
      var shaft = a.relative(facing());
      for (int y = (int) Math.floor(Math.min(getY(), next));
          y < Math.max(next, getY()) + HEIGHT + 2;
          y++) {
        var pos = shaft.atY(y);
        if (!lane(level(), pos)) return true;
        if (level() instanceof ServerLevel l
            && l.getBlockState(pos).getBlock() instanceof LandingGate)
          LandingGate.open(l, pos.below().relative(facing().getOpposite()), facing(), 1);
      }
    }
    return false;
  }

  // Only the source owns items during transit. Commit a matching stack in one server tick.
  private boolean deliver() {
    if (span() > 1 && level() instanceof ServerLevel l)
      return Transit.transfer(
          Transit.store(l, start.relative(facing().getOpposite()), Industry.Kind.FREIGHT_PLATFORM),
          Transit.store(l, end.relative(facing().getOpposite()), Industry.Kind.FREIGHT_PLATFORM),
          pallets,
          true);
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
      if (running()
          && !Double.isNaN(lastRideHeight)
          && hasPassenger(
              e -> e instanceof net.minecraft.world.entity.player.Player p && p.isLocalPlayer()))
        VerticalRender.riding(getY() - lastRideHeight);
      lastRideHeight = getY();
      previous = travel;
      travel = Math.clamp(travel + (open() ? .17f : -.17f), 0, 1);
      return;
    }
    boolean passenger =
        action == Action.RIDE
            || action == Action.PAIR
            || action == Action.CREW
            || action == Action.EXPRESS
            || action == Action.CART
            || action == Action.CABIN3
            || action == Action.CABIN5;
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
    boolean hold = !atStop && (powered && rpm <= 0 || l.hasNeighborSignal(start));
    if (Math.abs(remaining) < 3) LandingGate.open(l, end, facing(), lanes());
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
    if (hold != braked()) entityData.set(FLAGS, entityData.get(FLAGS) ^ BRAKED);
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
    double limit =
        powered ? Math.clamp(rpm / 128., .08, express() ? 1.6 : 1.) : express() ? 1.35 : .6;
    limit = Math.min(1.6, limit * (pace == 1 ? 1.35 : pace == 2 ? .55 : 1));
    velocity =
        Math.min(
            limit, velocity == 0 ? .16 : velocity + (ramp == 1 ? .08 : ramp == 2 ? .018 : .04));
    double speed = Math.min(velocity, .12 + Math.abs(remaining) * .2);
    double next = getY() + Math.clamp(remaining, -speed, speed);
    boolean abort = hold || blocked(next);
    boolean finish = Math.abs(remaining) <= speed;
    if (!abort && (span() > 1 || pace == 1 || express() || tickCount % 3 == 0)) {
      var area =
          new AABB(
              getX() - .48,
              Math.min(getY(), next),
              getZ() - .48,
              getX() + .48,
              Math.max(getY(), next) + 2.25,
              getZ() + .48);
      area = room(area, facing(), span());
      if (wide())
        area =
            area.expandTowards(
                (lanes() - 1) * right().getStepX(), 0, (lanes() - 1) * right().getStepZ());
      abort =
          !l.getEntitiesOfClass(
                  LivingEntity.class,
                  area,
                  e -> e.isAlive() && !e.isSpectator() && !hasPassenger(e))
              .isEmpty();
    }
    if (!abort && finish && passenger)
      for (int i = 0; i < lanes(); i++) {
        var stop = end.relative(right(), i);
        if (occupied(l, stop)
            || !l.getEntitiesOfClass(AbstractMinecart.class, new AABB(stop.above())).isEmpty())
          abort = true;
      }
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
      if (e instanceof AbstractMinecart vehicle) {
        var dest = abort ? start : end;
        if (!safe(l, dest)
            || occupied(l, dest)
            || !l.getEntitiesOfClass(AbstractMinecart.class, new AABB(dest.above())).isEmpty()) {
          dest = null;
          for (var floor : stops(l, start)) {
            if (safe(l, floor)
                && !occupied(l, floor)
                && l.getEntitiesOfClass(AbstractMinecart.class, new AABB(floor.above()))
                    .isEmpty()) {
              dest = floor;
              break;
            }
          }
        }
        vehicle.stopRiding();
        vehicle.setDeltaMovement(Vec3.ZERO);
        if (dest != null) vehicle.moveTo(Vec3.atBottomCenterOf(dest.above()));
        vehicle.fallDistance = 0;
      } else if (e instanceof ServerPlayer rider) {
        if (!abort) {
          Links.note(rider, "rode");
          var panelPos = end.relative(facing().getOpposite()).above();
          var label =
              l.hasChunkAt(panelPos) && l.getBlockEntity(panelPos) instanceof LiftPanel.Sign sign
                  ? sign.label()
                  : "";
          rider.displayClientMessage(
              Component.literal("Arrived  •  " + label + "   Y " + end.getY()), true);
        }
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
