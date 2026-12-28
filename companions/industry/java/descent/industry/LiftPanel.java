package descent.industry;

import com.mojang.serialization.MapCodec;
import descent.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;

public final class LiftPanel extends HorizontalDirectionalBlock implements EntityBlock {
  private static final MapCodec<LiftPanel> CODEC = simpleCodec(LiftPanel::new);
  public static final BooleanProperty LIT = BlockStateProperties.LIT;
  static final BooleanProperty POWER = BlockStateProperties.POWERED;

  LiftPanel(Properties p) {
    super(p);
    registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(POWER, false));
  }

  @Override
  public MapCodec<LiftPanel> codec() {
    return CODEC;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
    b.add(FACING, LIT, POWER);
  }

  @Override
  public BlockState getStateForPlacement(BlockPlaceContext ctx) {
    return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
    return new Sign(p, s);
  }

  static BlockPos floor(BlockPos panel, BlockState state) {
    return panel.below().relative(state.getValue(FACING));
  }

  static boolean connects(Level level, BlockPos pos, BlockState panel) {
    var station = level.getBlockState(floor(pos, panel));
    return station.is(IndustryMod.STATION.get())
        && station.getValue(FACING) == panel.getValue(FACING);
  }

  static void flash(ServerLevel l, BlockPos pos) {
    var s = l.getBlockState(pos);
    if (!s.is(LiftWorks.PANEL.get())) return;
    l.setBlock(pos, s.setValue(LIT, true), 3);
    l.scheduleTick(pos, s.getBlock(), 12);
  }

  @Override
  protected void tick(BlockState s, ServerLevel l, BlockPos pos, RandomSource r) {
    l.setBlock(pos, s.setValue(LIT, false), 3);
  }

  @Override
  protected void neighborChanged(
      BlockState s, Level l, BlockPos pos, Block block, BlockPos source, boolean moving) {
    if (!(l instanceof ServerLevel server)) return;
    boolean powered = l.hasNeighborSignal(pos);
    if (powered == s.getValue(POWER)) return;
    l.setBlock(pos, s.setValue(POWER, powered), 2);
    if (powered && connects(l, pos, s) && Lift.call(server, floor(pos, s)) == null)
      flash(server, pos);
  }

  @Override
  protected ItemInteractionResult useItemOn(
      ItemStack stack,
      BlockState s,
      Level l,
      BlockPos pos,
      Player user,
      InteractionHand hand,
      BlockHitResult hit) {
    if (stack.is(Items.REDSTONE) || stack.is(Items.SLIME_BALL)) {
      if (user instanceof ServerPlayer p
          && p.mayBuild()
          && l.mayInteract(p, pos)
          && l.getBlockEntity(pos) instanceof Sign sign) {
        if (stack.is(Items.REDSTONE)) sign.pace = (sign.pace + 1) % 3;
        else sign.ramp = (sign.ramp + 1) % 3;
        sign.rename(sign.label);
        Industry.say(
            p,
            "Speed "
                + new String[] {"Normal", "Quick", "Slow"}[sign.pace]
                + " • Acceleration "
                + new String[] {"Normal", "Firm", "Gentle"}[sign.ramp]);
        flash(p.serverLevel(), pos);
      }
      return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }
    if (stack.getItem() instanceof net.minecraft.world.item.DyeItem dye) {
      if (user instanceof ServerPlayer p
          && user.mayBuild()
          && l.mayInteract(p, pos)
          && l.getBlockEntity(pos) instanceof Sign sign) {
        sign.paint(dye.getDyeColor().getTextureDiffuseColor());
        stack.consume(1, user);
        flash(p.serverLevel(), pos);
      }
      return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }
    if (!stack.is(Items.PAPER) || !stack.has(DataComponents.CUSTOM_NAME))
      return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    if (user instanceof ServerPlayer p
        && user.mayBuild()
        && l.mayInteract(p, pos)
        && l.getBlockEntity(pos) instanceof Sign sign) {
      sign.rename(stack.getHoverName().getString(24));
      flash(p.serverLevel(), pos);
    }
    return ItemInteractionResult.sidedSuccess(l.isClientSide);
  }

  @Override
  protected InteractionResult useWithoutItem(
      BlockState s, Level l, BlockPos pos, Player user, BlockHitResult hit) {
    if (user instanceof ServerPlayer p && !user.isSpectator()) {
      if (user.isShiftKeyDown()
          && user.mayBuild()
          && l.mayInteract(p, pos)
          && l.getBlockEntity(pos) instanceof Sign sign) sign.rename("");
      else if (!connects(l, pos, s)) Lift.tell(p, "panel");
      else if (hit.getDirection() == s.getValue(FACING) && hit.getLocation().y - pos.getY() < .36) {
        Lift.tell(p, Lift.call(p.serverLevel(), floor(pos, s)));
      } else LiftNetwork.open(p, pos, s);
      flash(p.serverLevel(), pos);
    }
    return InteractionResult.sidedSuccess(l.isClientSide);
  }

  public static final class Sign extends BlockEntity {
    private int tint = -1;
    int pace, ramp;

    public int tint() {
      return tint;
    }

    public void paint(int color) {
      tint = color;
      rename(label);
    }

    private String label = "";

    Sign(BlockPos pos, BlockState state) {
      super(LiftWorks.SIGNS.get(), pos, state);
    }

    public String label() {
      return label;
    }

    public void rename(String text) {
      label = net.minecraft.util.StringUtil.filterText(text).strip();
      setChanged();
      if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
      super.saveAdditional(tag, lookup);
      tag.putString("Label", label);
      tag.putInt("Tint", tint);
      tag.putInt("Pace", pace);
      tag.putInt("Ramp", ramp);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
      super.loadAdditional(tag, lookup);
      label = tag.getString("Label");
      tint = tag.contains("Tint") ? tag.getInt("Tint") : -1;
      pace = Math.clamp(tag.getInt("Pace"), 0, 2);
      ramp = Math.clamp(tag.getInt("Ramp"), 0, 2);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
      return saveCustomOnly(lookup);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
    }
  }
}
