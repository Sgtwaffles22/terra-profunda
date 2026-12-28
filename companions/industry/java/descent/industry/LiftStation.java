package descent.industry;

import com.mojang.serialization.MapCodec;
import descent.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.phys.BlockHitResult;

public final class LiftStation extends HorizontalDirectionalBlock {
  private static final MapCodec<LiftStation> CODEC = simpleCodec(LiftStation::new);

  LiftStation(Properties props) {
    super(props);
  }

  protected MapCodec<LiftStation> codec() {
    return CODEC;
  }

  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(FACING);
  }

  public BlockState getStateForPlacement(BlockPlaceContext ctx) {
    return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
  }

  @Override
  public void appendHoverText(
      net.minecraft.world.item.ItemStack stack,
      net.minecraft.world.item.Item.TooltipContext ctx,
      java.util.List<Component> text,
      net.minecraft.world.item.TooltipFlag flag) {
    text.add(
        Component.translatable("descent.lift.tip1").withStyle(net.minecraft.ChatFormatting.GRAY));
    text.add(
        Component.translatable("descent.lift.tip2").withStyle(net.minecraft.ChatFormatting.AQUA));
  }

  protected InteractionResult useWithoutItem(
      BlockState state, Level level, BlockPos pos, Player user, BlockHitResult hit) {
    if (user instanceof ServerPlayer p) {
      Direction side = state.getValue(FACING);
      double along =
          hit.getLocation()
              .subtract(pos.getCenter())
              .dot(net.minecraft.world.phys.Vec3.atLowerCornerOf(side.getNormal()));
      String result = Lift.board(p, pos, along > 0 ? -1 : 1);
      if (result != null)
        p.displayClientMessage(Component.translatable("descent.lift." + result), true);
    }
    return InteractionResult.sidedSuccess(level.isClientSide);
  }
}
