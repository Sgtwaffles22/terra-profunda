package descent.gear;

import java.util.Set;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/** Only the changed centre can start a cut. Never harvest an extra block by writing air. */
public final class SeamCut {
  private SeamCut() {}

  private static final Set<Block> ROCK =
      Set.of(
          Blocks.STONE,
          Blocks.DEEPSLATE,
          Blocks.TUFF,
          Blocks.GRANITE,
          Blocks.DIORITE,
          Blocks.ANDESITE,
          Blocks.CALCITE,
          Blocks.NETHERRACK,
          Blocks.BASALT,
          Blocks.BLACKSTONE,
          Blocks.SMOOTH_BASALT,
          Blocks.END_STONE);
  private static final Direction[] SIDES = Direction.values();

  private static boolean dry(ServerLevel level, BlockPos pos) {
    for (var facing : SIDES) {
      BlockPos next = pos.relative(facing);
      if (!level.isLoaded(next) || !level.getFluidState(next).isEmpty()) return false;
    }
    return true;
  }

  private static boolean allowed(ServerPlayer p, BlockPos pos, ItemStack tool) {
    var level = p.serverLevel();
    return !p.isShiftKeyDown()
        && p.isAlive()
        && p.gameMode.getGameModeForPlayer() == GameType.SURVIVAL
        && !tool.isEmpty()
        && p.getMainHandItem() == tool
        && level.isLoaded(pos)
        && level.getWorldBorder().isWithinBounds(pos)
        && p.canInteractWithBlock(pos, 0)
        && level.mayInteract(p, pos);
  }

  public static BlockState start(ServerPlayer p, BlockPos pos, ItemStack tool) {
    if (!(tool.getItem() instanceof Equipment.Hammer) || !allowed(p, pos, tool)) return null;
    var level = p.serverLevel();
    var state = level.getBlockState(pos);
    return ROCK.contains(state.getBlock())
            && state.getFluidState().isEmpty()
            && !state.hasBlockEntity()
            && tool.isCorrectToolForDrops(state)
            && dry(level, pos)
        ? state
        : null;
  }

  public static void sides(
      ServerPlayer p, BlockPos centre, ItemStack tool, BlockState original, Direction right) {
    ServerLevel level = p.serverLevel();
    if (!allowed(p, centre, tool) || !level.getBlockState(centre).isAir() || !dry(level, centre))
      return;
    for (int offset = 1; offset >= -1; offset -= 2) {
      BlockPos next = centre.relative(right, offset);
      if (!allowed(p, next, tool) || !dry(level, next)) break;
      var state = level.getBlockState(next);
      if (!state.is(original.getBlock())
          || state.hasBlockEntity()
          || !state.getFluidState().isEmpty()
          || !tool.isCorrectToolForDrops(state)) continue;
      // Fires the standard BreakEvent and charges vanilla wear (including Unbreaking) per block.
      if (!p.gameMode.destroyBlock(next)
          || !level.isLoaded(next)
          || !level.getBlockState(next).isAir()) break;
    }
  }
}
