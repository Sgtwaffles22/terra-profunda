package descent.industry;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.*;
import descent.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.*;

/** This class is only loaded with Create present. The vertical spindle takes power from below. */
public final class CreateWinch extends KineticBlock implements EntityBlock {
  private static final MapCodec<CreateWinch> CODEC = simpleCodec(CreateWinch::new);
  public static DeferredHolder<BlockEntityType<?>, BlockEntityType<Drive>> TYPE;

  static void register(DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    var block =
        blocks.registerBlock("lift_winch", CreateWinch::new, LiftWorks.metal().noOcclusion());
    items.registerSimpleBlockItem(block);
    TYPE =
        LiftWorks.TYPES.register(
            "lift_winch", () -> BlockEntityType.Builder.of(Drive::new, block.get()).build(null));
  }

  private CreateWinch(Properties props) {
    super(props);
  }

  @Override
  public MapCodec<CreateWinch> codec() {
    return CODEC;
  }

  @Override
  public Direction.Axis getRotationAxis(BlockState state) {
    return Direction.Axis.Y;
  }

  @Override
  public boolean hasShaftTowards(LevelReader l, BlockPos pos, BlockState state, Direction face) {
    return face == Direction.DOWN;
  }

  @Override
  public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
    return new Drive(pos, state);
  }

  @Override
  public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
      Level l, BlockState s, BlockEntityType<T> type) {
    return type == TYPE.get() ? (level, pos, state, be) -> ((Drive) be).tick() : null;
  }

  static BlockState outlet(BlockState state) {
    return state
        .setValue(
            com.simibubi.create.content.logistics.funnel.AbstractDirectionalFunnelBlock.FACING,
            Direction.EAST)
        .setValue(com.simibubi.create.content.logistics.funnel.FunnelBlock.EXTRACTING, true);
  }

  static void station(WorldGenLevel l, BlockPos b, boolean dir) {
    if (l.getBlockEntity(b)
        instanceof com.simibubi.create.content.trains.station.StationBlockEntity be) {
      var tag = new net.minecraft.nbt.CompoundTag();
      tag.put("TargetTrack", net.minecraft.nbt.NbtUtils.writeBlockPos(new BlockPos(0, 0, -3)));
      tag.putBoolean("TargetDirection", dir);
      tag.putBoolean("Ortho", true);
      be.edgePoint.read(tag, l.registryAccess(), false);
      be.setChanged();
    }
  }

  static BlockState straight(BlockState s, boolean x) {
    return x
        ? track(s)
        : s.setValue(
            com.simibubi.create.content.trains.track.TrackBlock.SHAPE,
            com.simibubi.create.content.trains.track.TrackShape.ZO);
  }

  static BlockState track(BlockState state) {
    return state.setValue(
        com.simibubi.create.content.trains.track.TrackBlock.SHAPE,
        com.simibubi.create.content.trains.track.TrackShape.XO);
  }

  public static final class Drive extends KineticBlockEntity implements LiftWorks.Drive {
    Drive(BlockPos pos, BlockState state) {
      super(TYPE.get(), pos, state);
    }

    @Override
    public float calculateStressApplied() {
      return lastStressApplied = 4f;
    }

    @Override
    public float rpm() {
      return getSpeed();
    }
  }
}
