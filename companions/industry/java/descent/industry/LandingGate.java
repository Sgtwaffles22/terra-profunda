package descent.industry;

import com.mojang.serialization.MapCodec;
import descent.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.registries.DeferredBlock;

public final class LandingGate extends HorizontalDirectionalBlock {
  static DeferredBlock<LandingGate> BLOCK;
  static final BooleanProperty OPEN = BlockStateProperties.OPEN;

  LandingGate(Properties p) {
    super(p);
    registerDefaultState(defaultBlockState().setValue(OPEN, false));
  }

  protected MapCodec<LandingGate> codec() {
    return simpleCodec(LandingGate::new);
  }

  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(FACING, OPEN);
  }

  public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c) {
    return defaultBlockState().setValue(FACING, c.getHorizontalDirection());
  }

  protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext ctx) {
    return switch (s.getValue(FACING)) {
      case EAST -> box(0, 0, 0, 2, 16, 16);
      case WEST -> box(14, 0, 0, 16, 16, 16);
      case NORTH -> box(0, 0, 14, 16, 16, 16);
      default -> box(0, 0, 0, 16, 16, 2);
    };
  }

  protected VoxelShape getCollisionShape(
      BlockState s, BlockGetter l, BlockPos p, CollisionContext ctx) {
    return s.getValue(OPEN) ? Shapes.empty() : getShape(s, l, p, ctx);
  }

  static void open(ServerLevel l, BlockPos floor, Direction facing, int lanes) {
    for (int i = 0; i < lanes; i++) {
      var p = floor.relative(facing.getClockWise(), i).relative(facing).above();
      if (!l.hasChunkAt(p)) continue;
      var s = l.getBlockState(p);
      if (s.getBlock() instanceof LandingGate) {
        if (!s.getValue(OPEN)) l.setBlock(p, s.setValue(OPEN, true), 3);
        l.scheduleTick(p, s.getBlock(), 20);
      }
    }
  }

  protected void tick(BlockState s, ServerLevel l, BlockPos pos, RandomSource r) {
    if (!s.getValue(OPEN)) return;
    if (!l.getEntitiesOfClass(Lift.class, new AABB(pos).inflate(3, 1, 3)).isEmpty()
        || !l.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty())
      l.scheduleTick(pos, this, 10);
    else l.setBlock(pos, s.setValue(OPEN, false), 3);
  }
}
