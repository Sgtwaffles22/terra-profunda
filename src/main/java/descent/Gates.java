package descent;

import descent.api.NetherRegion;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

public final class Gates {
  private static final ResourceLocation KEY = ResourceLocation.parse("descent:below");
  private static final ResourceLocation STORY =
      ResourceLocation.parse("minecraft:story/enter_the_nether");
  private static final ResourceLocation ROOT = ResourceLocation.parse("minecraft:nether/root");

  public static boolean active(ServerLevel l) {
    return l.dimension() == Level.OVERWORLD
        && descent.Depth.supported(l.getMinBuildHeight())
        && l.getChunkSource().getGenerator().getBiomeSource() instanceof Strata;
  }

  public static boolean integrated(ServerLevel level) {
    return active(level) && !Depth.separate(level);
  }

  private static boolean completed(ServerPlayer p, ResourceLocation id) {
    var a = p.serverLevel().getServer().getAdvancements().get(id);
    return a != null && p.getAdvancements().getOrStartProgress(a).isDone();
  }

  private static void award(ServerPlayer p, ResourceLocation id, String criterion) {
    var a = p.serverLevel().getServer().getAdvancements().get(id);
    if (a != null) p.getAdvancements().award(a, criterion);
  }

  public static void tick(ServerPlayer p) {
    if (p.isSpectator() || !p.isAlive() || !integrated(p.serverLevel())) {
      if (p.hasData(Descent.WAS_BELOW)) p.removeData(Descent.WAS_BELOW);
      return;
    }
    boolean below = NetherRegion.isNether(p.serverLevel(), p.blockPosition());
    Boolean previous = p.getExistingDataOrNull(Descent.WAS_BELOW);
    if (previous == null || previous != below) {
      p.setData(Descent.WAS_BELOW, below);
      // Only notify advancement listeners. No travel event, respawn or world switch.
      if (previous != null) {
        CriteriaTriggers.CHANGED_DIMENSION.trigger(
            p, below ? Level.OVERWORLD : Level.NETHER, below ? Level.NETHER : Level.OVERWORLD);
      }
    }
    if (!below || unlocked(p)) return;
    award(p, ROOT, "entered_nether");
    award(p, STORY, "entered_nether");
    award(p, KEY, "descended");
    if (unlocked(p)) p.displayClientMessage(Component.translatable("descent.unlocked"), true);
  }

  public static boolean unlocked(ServerPlayer p) {
    return completed(p, KEY) && completed(p, STORY);
  }

  public static boolean allowed(Entity e) {
    return e instanceof ServerPlayer p && !p.isPassenger() && !p.isVehicle() && unlocked(p);
  }

  private static BlockPos at(BlockPos base, Direction.Axis axis, int u, int v, int w) {
    return axis == Direction.Axis.X ? base.offset(u, v, w) : base.offset(w, v, u);
  }

  private static boolean room(ServerLevel l, BlockPos base, Direction.Axis axis) {
    for (int u = -1; u <= 2; u++)
      for (int w = -1; w <= 1; w++) {
        if (!l.getWorldBorder().isWithinBounds(at(base, axis, u, 0, w))) return false;
        for (int v = -1; v <= 3; v++) {
          if (!l.getBlockState(at(base, axis, u, v, w)).isAir()) return false;
        }
      }
    return true;
  }

  private static void build(ServerLevel l, BlockPos base, Direction.Axis axis) {
    for (int u = -1; u <= 2; u++)
      for (int w = -1; w <= 1; w++)
        l.setBlock(
            at(base, axis, u, -1, w), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
    for (int u = -1; u <= 2; u++)
      for (int v = 0; v <= 3; v++) {
        if (u == -1 || u == 2 || v == 3)
          l.setBlock(
              at(base, axis, u, v, 0), Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
      }
    var portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, axis);
    for (int u = 0; u < 2; u++)
      for (int v = 0; v < 3; v++)
        l.setBlock(
            at(base, axis, u, v, 0), portal, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
  }

  public static DimensionTransition travel(ServerLevel l, Entity e, BlockPos origin) {
    if (!integrated(l) || !allowed(e)) return null;
    var state = l.getBlockState(origin);
    if (state.getBlock() != Blocks.NETHER_PORTAL) return null;
    var axis = state.getValue(NetherPortalBlock.AXIS);
    // Use one anchor for the whole frame, regardless of which portal block was touched.
    for (int i = 0; i < 20; i++) {
      var left = at(origin, axis, -1, 0, 0);
      if (l.getBlockState(left).getBlock() != Blocks.NETHER_PORTAL) break;
      origin = left;
    }
    for (int i = 0;
        i < 20 && l.getBlockState(origin.below()).getBlock() == Blocks.NETHER_PORTAL;
        i++) origin = origin.below();
    int boundary = Depth.netherTop(l);
    boolean down = origin.getY() > boundary;
    int x = origin.getX(), z = origin.getZ();
    // Preserve the horizontal column and prefer existing frames over empty space.
    BlockPos dest = null;
    for (int y = down ? boundary - 2 : 318;
        y >= (down ? l.getMinBuildHeight() + 1 : boundary + 1);
        y--) {
      var b = new BlockPos(x, y, z);
      if (l.getBlockState(b).getBlock() == Blocks.NETHER_PORTAL
          && l.getBlockState(b.above()).getBlock() == Blocks.NETHER_PORTAL
          && l.getBlockState(b.below()).getBlock() == Blocks.OBSIDIAN) {
        dest = b;
        break;
      }
    }
    if (dest == null) {
      int low =
          down
              ? l.getMinBuildHeight() + 5
              : Math.max(
                  -60,
                  l.getHeight(
                      net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z));
      int high = down ? boundary - 4 : 315;
      for (int y = down ? high : low; y >= low && y <= high; y += down ? -1 : 1) {
        var b = new BlockPos(x, y, z);
        if (!l.getBlockState(b).isAir()) continue;
        if (down) {
          boolean nearFloor = false;
          for (int offset = 2; offset <= 6; offset++) {
            var floor = b.below(offset);
            if (l.getBlockState(floor).isSolidRender(l, floor)) {
              nearFloor = true;
              break;
            }
          }
          if (!nearFloor) continue;
        }
        if (room(l, b, axis)) {
          dest = b;
          build(l, b, axis);
          break;
        }
      }
    }
    if (dest == null) {
      ((ServerPlayer) e).displayClientMessage(Component.translatable("descent.blocked"), true);
      return null;
    }
    return new DimensionTransition(
        l,
        Vec3.atBottomCenterOf(dest),
        Vec3.ZERO,
        e.getYRot(),
        e.getXRot(),
        DimensionTransition.PLAY_PORTAL_SOUND);
  }
}
