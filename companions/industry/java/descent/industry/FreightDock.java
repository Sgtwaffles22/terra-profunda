package descent.industry;

import com.mojang.serialization.MapCodec;
import descent.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class FreightDock extends Block implements EntityBlock {
  private static final MapCodec<FreightDock> CODEC = simpleCodec(FreightDock::new);
  static final BooleanProperty FULL = BlockStateProperties.OCCUPIED;
  private static final BooleanProperty POWER = BlockStateProperties.POWERED;

  FreightDock(Properties p) {
    super(p);
    registerDefaultState(defaultBlockState().setValue(FULL, false).setValue(POWER, false));
  }

  @Override
  public MapCodec<FreightDock> codec() {
    return CODEC;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(FULL, POWER);
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
    return new Store(p, s);
  }

  @Override
  protected boolean hasAnalogOutputSignal(BlockState s) {
    return true;
  }

  @Override
  protected int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) {
    return s.getValue(FULL) ? 15 : 0;
  }

  // A rising pulse sends to the nearest dock. The panel defines the shaft direction.
  @Override
  protected void neighborChanged(
      BlockState s, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
    if (!(level instanceof ServerLevel l)) return;
    boolean power = l.hasNeighborSignal(pos);
    if (power == s.getValue(POWER)) return;
    l.setBlock(pos, s.setValue(POWER, power), 2);
    if (!power || !s.getValue(FULL)) return;
    var panel = l.getBlockState(pos.above());
    if (!panel.is(LiftWorks.PANEL.get()) || !LiftPanel.connects(l, pos.above(), panel)) return;
    var floor = LiftPanel.floor(pos.above(), panel);
    BlockPos target = null;
    for (var stop : Lift.stops(l, floor)) {
      if (stop.equals(floor) || !(l.getBlockEntity(pos.atY(stop.getY())) instanceof Store))
        continue;
      if (target == null
          || Math.abs(stop.getY() - pos.getY()) < Math.abs(target.getY() - pos.getY()))
        target = stop;
    }
    if (target != null && Lift.dispatch(l, floor, target, null, LiftNetwork.Action.FREIGHT) == null)
      LiftPanel.flash(l, pos.above());
  }

  @Override
  protected void onRemove(BlockState s, Level l, BlockPos p, BlockState next, boolean moving) {
    if (!next.is(this) && !l.isClientSide && l.getBlockEntity(p) instanceof Store dock) {
      Containers.dropItemStack(
          l, p.getX(), p.getY(), p.getZ(), dock.items.getStackInSlot(0).copy());
      l.updateNeighbourForOutputSignal(p, this);
    }
    super.onRemove(s, l, p, next, moving);
  }

  @Override
  protected ItemInteractionResult useItemOn(
      ItemStack stack,
      BlockState state,
      Level level,
      BlockPos pos,
      Player player,
      InteractionHand hand,
      BlockHitResult hit) {
    if (stack.isEmpty() || player.isShiftKeyDown())
      return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    if (!level.isClientSide
        && level.getBlockEntity(pos) instanceof Store dock
        && !player.isSpectator()) {
      var rest = dock.items.insertItem(0, stack.copy(), false);
      if (!player.isCreative()) player.setItemInHand(hand, rest);
    }
    return ItemInteractionResult.sidedSuccess(level.isClientSide);
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState s, Level l, BlockPos p, Player user, BlockHitResult hit) {
    if (!l.isClientSide && !user.isSpectator() && l.getBlockEntity(p) instanceof Store dock)
      user.getInventory().placeItemBackInInventory(dock.items.extractItem(0, 99, false));
    return InteractionResult.sidedSuccess(l.isClientSide);
  }

  public static final class Store extends BlockEntity {
    Store(BlockPos p, BlockState s) {
      super(LiftWorks.STORES.get(), p, s);
    }

    public final ItemStackHandler items =
        new ItemStackHandler(1) {
          @Override
          protected void onContentsChanged(int slot) {
            setChanged();
            if (level != null && !isRemoved()) {
              var state = getBlockState();
              boolean full = !getStackInSlot(0).isEmpty();
              if (state.getValue(FULL) != full)
                level.setBlock(worldPosition, state.setValue(FULL, full), 3);
            }
          }
        };

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
      super.saveAdditional(tag, lookup);
      tag.put("Cargo", items.serializeNBT(lookup));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
      super.loadAdditional(tag, lookup);
      items.deserializeNBT(lookup, tag.getCompound("Cargo"));
    }
  }
}
