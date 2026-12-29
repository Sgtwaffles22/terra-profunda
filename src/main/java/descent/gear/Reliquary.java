package descent.gear;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

/** A single break resolves one normal block loot table. No inventory ticking or extra awards. */
public final class Reliquary extends Block {
  private static final MapCodec<Reliquary> CODEC = simpleCodec(Reliquary::new);
  private static final VoxelShape SHAPE = Block.box(1, 0, 2, 15, 12, 14);

  public Reliquary(Properties properties) {
    super(properties);
  }

  @Override
  public MapCodec<Reliquary> codec() {
    return CODEC;
  }

  @Override
  protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext ctx) {
    return SHAPE;
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
    if (!p.mayBuild() || p.isSpectator() || p.isCreative() || !p.getMainHandItem().isEmpty())
      return InteractionResult.PASS;
    if (p instanceof ServerPlayer server
        && (!p.isAlive()
            || !l.isLoaded(pos)
            || !p.canInteractWithBlock(pos, 0)
            || !l.mayInteract(p, pos)
            || !l.getBlockState(pos).is(this)
            || !server.gameMode.destroyBlock(pos))) return InteractionResult.FAIL;
    return InteractionResult.sidedSuccess(l.isClientSide);
  }
}
