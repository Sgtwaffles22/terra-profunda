package descent;

import com.mojang.math.Transformation;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.joml.Vector3f;

/** Single rider platform. The adjacent station is a permanent floor, never replaced by the car. */
public final class Lift extends Display.BlockDisplay {
  private BlockPos start, end;
  private boolean arrived;
  private static final double HEIGHT = .25;

  public Lift(EntityType<?> type, Level world) {
    super(type, world);
  }

  private static boolean clear(Level l, BlockPos p) {
    return !l.isOutsideBuildHeight(p) && l.getBlockState(p).isAir();
  }

  private static boolean safe(Level l, BlockPos floor) {
    return l.getWorldBorder().isWithinBounds(floor)
        && l.getBlockState(floor).is(Descent.STATION.get())
        && clear(l, floor.above())
        && clear(l, floor.above(2));
  }

  /** Called on interaction only. No block entity, station polling or chunk tickets. */
  public static String board(ServerPlayer p, BlockPos floor, int step) {
    var l = p.serverLevel();
    if (Math.abs(step) != 1
        || p.isPassenger()
        || p.isVehicle()
        || p.isSpectator()
        || !p.isAlive()
        || p.isShiftKeyDown()
        || p.getBbHeight() > 2
        || p.getBbWidth() > .98
        || !safe(l, floor)
        || !p.blockPosition().equals(floor.above())) return "stand";
    var state = l.getBlockState(floor);
    BlockPos shaft = floor.relative(state.getValue(LiftStation.FACING));
    if (!l.getWorldBorder().isWithinBounds(shaft) || !l.hasChunkAt(shaft)) return "blocked";
    var cursor = floor.mutable();
    do {
      cursor.move(0, step, 0);
      if (l.isOutsideBuildHeight(cursor)) return "missing";
    } while (l.getBlockState(cursor) != state);
    var stop = cursor.immutable();
    if (!safe(l, stop)) return "blocked";
    if (!l.getEntitiesOfClass(
            LivingEntity.class, new AABB(stop.above()).expandTowards(0, 1, 0), Entity::isAlive)
        .isEmpty()) return "busy";
    int low = Math.min(stop.getY(), floor.getY()), high = Math.max(stop.getY(), floor.getY());
    for (int y = low; y <= high + 2; y++)
      if (!clear(l, cursor.set(shaft.getX(), y, shaft.getZ()))) return "blocked";
    var path = new AABB(shaft.atY(low)).expandTowards(0, high - low + 2, 0);
    if (!l.getEntities(
            p, path, e -> e.isAlive() && (e instanceof LivingEntity || e instanceof Lift))
        .isEmpty()) return "busy";
    // Other riders may still be approaching this segment from a different floor.
    if (!l.getEntitiesOfClass(
            Lift.class,
            new AABB(shaft.atY(l.getMinBuildHeight())).expandTowards(0, l.getHeight(), 0),
            Lift::isAlive)
        .isEmpty()) return "busy";
    var lift = new Lift(Descent.LIFT.get(), l);
    lift.start = floor.immutable();
    lift.end = stop;
    lift.setPos(shaft.getX() + .5, floor.getY() + 1 - HEIGHT, shaft.getZ() + .5);
    var tag = new CompoundTag();
    tag.put("block_state", NbtUtils.writeBlockState(state));
    tag.putInt("teleport_duration", 2);
    var transform =
        new Transformation(
            new Vector3f(-.5f, 0, -.5f), null, new Vector3f(1, (float) HEIGHT, 1), null);
    tag.put(
        "transformation",
        Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, transform).getOrThrow());
    lift.configure(tag);
    if (!l.addFreshEntity(lift)) return "busy";
    if (!p.startRiding(lift, true)) {
      lift.discard();
      return "busy";
    }
    lift.positionRider(p);
    l.playSound(null, floor, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, .6f, 1.2f);
    return null;
  }

  private void configure(CompoundTag t) {
    super.readAdditionalSaveData(t);
  }

  @Override
  protected void addAdditionalSaveData(CompoundTag t) {
    super.addAdditionalSaveData(t);
    if (start != null && end != null) {
      t.putLong("From", start.asLong());
      t.putLong("To", end.asLong());
    }
  }

  @Override
  protected void readAdditionalSaveData(CompoundTag t) {
    super.readAdditionalSaveData(t);
    if (t.contains("From") && t.contains("To")) {
      start = BlockPos.of(t.getLong("From"));
      end = BlockPos.of(t.getLong("To"));
    }
  }

  @Override
  public Vec3 getPassengerRidingPosition(Entity rider) {
    return position().add(0, HEIGHT, 0).add(rider.getVehicleAttachmentPoint(this));
  }

  @Override
  public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
    if (start != null && end != null) {
      var landing = arrived ? end : start;
      if (safe(level(), landing)) return Vec3.atBottomCenterOf(landing.above());
      // Both landings could be vandalized. Seek a nearby intact station.
      for (int dy = 1; dy < level().getHeight(); dy++) {
        if (safe(level(), landing.above(dy))) return Vec3.atBottomCenterOf(landing.above(dy + 1));
        if (safe(level(), landing.below(dy))) return Vec3.atBottomCenterOf(landing.below(dy - 1));
      }
      rider.addEffect(
          new net.minecraft.world.effect.MobEffectInstance(
              net.minecraft.world.effect.MobEffects.SLOW_FALLING, 12000));
    }
    return position().add(0, HEIGHT, 0);
  }

  @Override
  public void tick() {
    super.tick();
    if (level().isClientSide) return;
    if (!(getFirstPassenger() instanceof ServerPlayer rider) || start == null || end == null) {
      discard();
      return;
    }
    rider.fallDistance = 0;
    double remaining = end.getY() + 1 - HEIGHT - getY();
    double speed = Math.min(.6, Math.min(.12 + tickCount * .04, .12 + Math.abs(remaining) * .2));
    double next = getY() + Math.clamp(remaining, -speed, speed);
    boolean blocked =
        !safe(level(), start)
            || !safe(level(), end)
            || level().getBlockState(start) != level().getBlockState(end);
    for (int y = (int) Math.floor(next); y < next + HEIGHT + 2; y++)
      if (!clear(level(), blockPosition().atY(y))) blocked = true;
    if (!blocked && Math.abs(remaining) <= speed)
      blocked =
          !level()
              .getEntitiesOfClass(
                  LivingEntity.class,
                  new AABB(end.above()).expandTowards(0, 1, 0),
                  e -> e != rider && e.isAlive())
              .isEmpty();
    if (!blocked) {
      setPos(getX(), next, getZ());
      positionRider(rider);
      if (Math.abs(remaining) > speed) return;
      arrived = true;
    }
    if (blocked) rider.displayClientMessage(Component.translatable("descent.lift.blocked"), true);
    rider.stopRiding();
    // Send the landing before discarding the vehicle, even when the client is interpolating.
    if (!rider.isPassenger())
      rider.connection.teleport(
          rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), rider.getXRot());
    level()
        .playSound(
            null,
            rider.blockPosition(),
            SoundEvents.NOTE_BLOCK_CHIME.value(),
            SoundSource.BLOCKS,
            .65f,
            1.35f);
    if (!isVehicle()) discard();
  }
}
