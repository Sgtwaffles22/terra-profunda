package descent.industry;

import descent.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.registries.*;

public final class LiftWorks {
  static final DeferredRegister<BlockEntityType<?>> TYPES =
      DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "descent");
  static DeferredBlock<LiftPanel> PANEL;
  static DeferredBlock<FreightDock> DOCK;
  public static DeferredHolder<BlockEntityType<?>, BlockEntityType<LiftPanel.Sign>> SIGNS;
  static DeferredHolder<BlockEntityType<?>, BlockEntityType<FreightDock.Store>> STORES;

  public interface Drive {
    float rpm();
  }

  static BlockBehaviour.Properties metal() {
    return BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
        .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK);
  }

  static void register(
      IEventBus bus, DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    PANEL =
        blocks.registerBlock(
            "lift_panel",
            LiftPanel::new,
            metal().noOcclusion().lightLevel(s -> s.getValue(LiftPanel.LIT) ? 12 : 5));
    DOCK = blocks.registerBlock("freight_dock", FreightDock::new, metal());
    items.registerSimpleBlockItem(PANEL);
    items.registerSimpleBlockItem(DOCK);
    SIGNS =
        TYPES.register(
            "lift_panel",
            () -> BlockEntityType.Builder.of(LiftPanel.Sign::new, PANEL.get()).build(null));
    STORES =
        TYPES.register(
            "freight_dock",
            () -> BlockEntityType.Builder.of(FreightDock.Store::new, DOCK.get()).build(null));
    bus.addListener(LiftWorks::capabilities);
    bus.addListener(LiftNetwork::register);
    if (ModList.get().isLoaded("create")) {
      CreateWinch.register(blocks, items);
      CrownDrive.register(blocks, items);
    }
    TYPES.register(bus);
  }

  static void capabilities(RegisterCapabilitiesEvent event) {
    event.registerBlockEntity(
        Capabilities.ItemHandler.BLOCK, STORES.get(), (dock, face) -> dock.items);
  }

  public static float rpm(Level level, BlockPos floor) {
    return level.getBlockEntity(floor.below()) instanceof Drive drive ? Math.abs(drive.rpm()) : -1;
  }

  private LiftWorks() {}
}
