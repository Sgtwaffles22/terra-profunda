package descent.industry;

import static descent.industry.Industry.*;
import static descent.industry.Industry.Kind.*;

import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.registries.*;

/** Short, local rail service. The originating warehouse retains the cargo until arrival. */
public final class Transit extends Display.BlockDisplay {
  public static DeferredHolder<EntityType<?>, EntityType<Transit>> TYPE;

  static void register() {
    TYPE =
        IndustryMod.ENTITIES.register(
            "rail_motor",
            () ->
                EntityType.Builder.<Transit>of(Transit::new, MobCategory.MISC)
                    .sized(.95f, .65f)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("descent:rail_motor"));
  }

  static final EntityDataAccessor<Integer> MODE =
      SynchedEntityData.defineId(Transit.class, EntityDataSerializers.INT);
  private List<BlockPos> path = List.of();
  private List<ItemStack> manifest;
  private int index, delay;
  private BlockPos depot, warehouse, target;
  private double progress;

  Transit(EntityType<?> type, Level level) {
    super(type, level);
  }

  protected void defineSynchedData(SynchedEntityData.Builder b) {
    super.defineSynchedData(b);
    b.define(MODE, 0);
  }

  public int mode() {
    return entityData.get(MODE) >> 2;
  }

  public Direction heading() {
    return Direction.from2DDataValue(entityData.get(MODE) & 3);
  }

  void face(Direction dir, int model) {
    entityData.set(MODE, dir.get2DDataValue() | (model << 2));
  }

  public AABB getBoundingBoxForCulling() {
    return getBoundingBox().inflate(mode() >= 2 ? 5 : 2);
  }

  public Vec3 getPassengerRidingPosition(Entity rider) {
    return position().add(0, .52, 0).add(rider.getVehicleAttachmentPoint(this));
  }

  private static Transit spawn(ServerLevel l, BlockPos at, Direction dir, int mode) {
    var car = TYPE.get().create(l);
    car.face(dir, mode);
    car.setPos(Vec3.atBottomCenterOf(at).add(0, .1, 0));
    var t = new CompoundTag();
    t.put("block_state", NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()));
    t.putInt("teleport_duration", 2);
    car.readAdditionalSaveData(t);
    return car;
  }

  static void cut(ServerLevel l, Works w, int ticks) {
    var dir = w.getBlockState().getValue(FACE);
    var head = w.getBlockPos().relative(dir, w.depth).above(w.profile == 0 ? 2 : 3);
    if (w.cutter == null || w.cutter.isRemoved()) {
      w.cutter = spawn(l, head, dir, w.profile + 2);
      if (!l.addFreshEntity(w.cutter)) {
        w.cutter = null;
        return;
      }
    } else w.cutter.setPos(Vec3.atBottomCenterOf(head).add(0, .1, 0));
    w.cutter.delay = ticks + 2;
  }

  static Works store(ServerLevel l, BlockPos at, Kind type) {
    return l.hasChunkAt(at) && l.getBlockEntity(at) instanceof Works w && w.kind == type ? w : null;
  }

  static BlockPos bin(ServerLevel l, BlockPos station, Kind kind) {
    for (Direction d : Direction.Plane.HORIZONTAL)
      if (store(l, station.relative(d), kind) != null) return station.relative(d);
    return null;
  }

  public static List<ItemStack> snapshot(Works w) {
    List<ItemStack> m = new ArrayList<>();
    for (int i = 0; i < w.stock.getSlots(); i++) m.add(w.stock.getStackInSlot(i).copy());
    return m;
  }

  static boolean transfer(Works a, Works b, List<ItemStack> manifest, boolean commit) {
    if (a == null
        || b == null
        || a == b
        || manifest == null
        || a.stock.getSlots() != manifest.size()) return false;
    var plan = new ItemStackHandler(b.stock.getSlots());
    for (int i = 0; i < plan.getSlots(); i++)
      plan.setStackInSlot(i, b.stock.getStackInSlot(i).copy());
    boolean any = false;
    for (int i = 0; i < manifest.size(); i++) {
      var s = manifest.get(i);
      if (!ItemStack.matches(s, a.stock.getStackInSlot(i))) return false;
      if (!s.isEmpty()) {
        any = true;
        if (!ItemHandlerHelper.insertItemStacked(plan, s.copy(), false).isEmpty()) return false;
      }
    }
    if (!any) return false;
    if (commit) {
      // A delivery may be collected or manually returned. Keep it off automatic departures until
      // restocked.
      if (b.kind == WAREHOUSE) b.received = true;
      for (int i = 0; i < manifest.size(); i++) a.stock.setStackInSlot(i, ItemStack.EMPTY);
      for (int i = 0; i < plan.getSlots(); i++) b.stock.setStackInSlot(i, plan.getStackInSlot(i));
    }
    return true;
  }

  private static boolean pass(ServerLevel l, BlockPos b) {
    if (!l.hasChunkAt(b) || !l.getWorldBorder().isWithinBounds(b)) return false;
    var s = l.getBlockState(b);
    return (s.is(Blocks.RAIL) || s.is(Railway.track()))
        && l.isEmptyBlock(b.above())
        && l.isEmptyBlock(b.above(2));
  }

  static void signal(ServerLevel l, Works w) {
    var b = w.getBlockPos();
    var f = w.getBlockState().getValue(FACE);
    boolean powered = l.hasNeighborSignal(b);
    if (w.kind == RAIL_SIGNAL) {
      boolean busy =
          !l.getEntitiesOfClass(
                  Transit.class, new AABB(b.above()).inflate(4, 1, 4), car -> car.mode() < 2)
              .isEmpty();
      w.active(powered || busy);
      w.status = powered ? "Hold" : busy ? "Occupied" : "Clear";
    } else {
      var rail = l.getBlockState(b.above());
      w.active(powered);
      w.status = powered ? "Branch right" : "Straight";
      if (rail.is(Blocks.RAIL)) {
        var shape =
            !powered
                ? (f.getAxis() == Direction.Axis.X ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH)
                : switch (f) {
                  case EAST -> RailShape.SOUTH_WEST;
                  case WEST -> RailShape.NORTH_EAST;
                  case NORTH -> RailShape.SOUTH_EAST;
                  default -> RailShape.NORTH_WEST;
                };
        if (rail.getValue(BlockStateProperties.RAIL_SHAPE) != shape)
          l.setBlock(b.above(), rail.setValue(BlockStateProperties.RAIL_SHAPE, shape), 2);
      }
    }
    w.wake(12);
  }

  private static Direction turn(ServerLevel l, BlockPos b, Direction incoming) {
    if (!l.getBlockState(b.below()).is(block(RAIL_SWITCH))) return incoming;
    var f = l.getBlockState(b.below()).getValue(FACE);
    if (l.hasNeighborSignal(b.below())) {
      if (incoming == f) return f.getClockWise();
      if (incoming == f.getCounterClockWise()) return f.getOpposite();
      return null;
    }
    return f.getAxis() == incoming.getAxis() ? incoming : null;
  }

  public static boolean dispatch(Works station, ServerPlayer p) {
    if (!(station.getLevel() instanceof ServerLevel l) || station.kind != DEPOT) return false;
    boolean freight = p == null;
    var origin = station.getBlockPos();
    BlockPos source = bin(l, origin, WAREHOUSE);
    if (freight) {
      var store = source == null ? null : store(l, source, WAREHOUSE);
      boolean empty = true;
      if (store != null)
        for (int i = 0; i < store.stock.getSlots(); i++)
          if (!store.stock.getStackInSlot(i).isEmpty()) {
            empty = false;
            break;
          }
      if (empty) {
        station.status = "Load an adjacent warehouse";
        return false;
      }
    }
    if (!freight
        && (p.isPassenger()
            || p.isSpectator()
            || p.level() != l
            || p.distanceToSqr(Vec3.atCenterOf(origin)) > 49)) return false;
    var dir = station.getBlockState().getValue(FACE);
    var start = origin.below(3);
    var cur = start;
    List<BlockPos> path = new ArrayList<>();
    Set<BlockPos> seen = new HashSet<>();
    for (int i = 0; i <= 128; i++) {
      if (!pass(l, cur) || !seen.add(cur)) break;
      path.add(cur);
      if (i > 0 && l.getBlockState(cur.above(3)).is(block(DEPOT))) {
        if (!l.getEntitiesOfClass(
                Transit.class,
                new AABB(start).inflate(130, 1, 130),
                e -> e.mode() < 2 && e.path.stream().anyMatch(seen::contains))
            .isEmpty()) {
          station.status = "Line occupied";
          if (p != null) say(p, station.status);
          return false;
        }
        var car = spawn(l, start, station.getBlockState().getValue(FACE), freight ? 1 : 0);
        car.path = List.copyOf(path);
        car.depot = origin;
        if (freight) {
          car.target = bin(l, cur.above(3), WAREHOUSE);
          car.warehouse = source;
          var from = store(l, source, WAREHOUSE);
          car.manifest = snapshot(from);
          if (car.target == null
              || !transfer(from, store(l, car.target, WAREHOUSE), car.manifest, false)) {
            station.status = "Check receiving warehouse";
            return false;
          }
        }
        if (!l.addFreshEntity(car)) return false;
        if (!freight) {
          if (!p.startRiding(car, true)) {
            car.discard();
            return false;
          }
          car.positionRider(p);
        }
        station.active(true);
        station.wake(20);
        station.status = "Departing";
        l.playSound(
            null, start, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, .8f, 1.1f);
        return true;
      }
      dir = turn(l, cur, dir);
      if (dir == null) break;
      cur = cur.relative(dir);
    }
    station.status = "No clear, loaded depot within 128 m";
    if (p != null) say(p, station.status);
    return false;
  }

  private void finish(ServerLevel l, boolean success) {
    if (success && mode() == 1)
      success =
          l.hasChunkAt(depot)
              && l.getBlockState(depot).is(block(DEPOT))
              && transfer(
                  store(l, warehouse, WAREHOUSE), store(l, target, WAREHOUSE), manifest, true);
    for (var e : getPassengers())
      if (e instanceof ServerPlayer p) {
        p.stopRiding();
        p.fallDistance = 0;
        if (success) {
          RailLog.line(p, path.getFirst(), path.getLast());
          Links.note(p, "train");
          say(p, "Arrived  •  " + path.getLast().toShortString());
        } else say(p, "Train stopped • check track");
      }
    l.playSound(
        null,
        blockPosition(),
        SoundEvents.NOTE_BLOCK_CHIME.value(),
        SoundSource.BLOCKS,
        .7f,
        success ? 1.25f : .6f);
    discard();
  }

  @Override
  public void tick() {
    super.tick();
    if (!(level() instanceof ServerLevel l)) return;
    if (mode() >= 2) {
      if (--delay <= 0) discard();
      return;
    }
    if (mode() == 0 && !isVehicle() || path.isEmpty()) {
      discard();
      return;
    }
    var at = path.get(index);
    var next = path.get(index + 1);
    if (!pass(l, at)
        || !pass(l, next)
        || !l.hasChunkAt(depot)
        || !l.getBlockState(depot).is(block(DEPOT))) {
      finish(l, false);
      return;
    }
    var d = Direction.fromDelta(next.getX() - at.getX(), 0, next.getZ() - at.getZ());
    if (index > 0
        && d != turn(l, at, heading())
        && l.getBlockState(at.below()).is(block(RAIL_SWITCH))
        && progress == 0) {
      finish(l, false);
      return;
    }
    if (l.getBlockState(next.below()).is(block(RAIL_SIGNAL)) && l.hasNeighborSignal(next.below())
        || !l.getEntitiesOfClass(
                LivingEntity.class,
                new AABB(next).expandTowards(0, 1, 0),
                e -> e.isAlive() && !hasPassenger(e) && !e.isSpectator())
            .isEmpty()) {
      if (++delay > 200) finish(l, false);
      return;
    }
    delay = 0;
    face(d, mode());
    progress = Math.min(1, progress + .25);
    setPos(Vec3.atBottomCenterOf(at).add(progress * d.getStepX(), .1, progress * d.getStepZ()));
    for (var e : getPassengers()) {
      e.fallDistance = 0;
      positionRider(e);
    }
    if (progress >= 1) {
      index++;
      progress = 0;
      if (index == path.size() - 1) finish(l, l.getBlockState(next.above(3)).is(block(DEPOT)));
    }
  }
}
