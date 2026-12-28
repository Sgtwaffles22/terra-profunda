package descent.inhabitants;

import descent.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.*;

@Mod("descent_inhabitants")
public final class InhabitantsMod {
  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("descent");
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("descent");
  static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, "descent");

  public InhabitantsMod(IEventBus bus) {
    if (FMLEnvironment.dist == Dist.CLIENT)
      descent.inhabitants.client.CitizenRenderers.register(bus);
    Refuge.register(bus);
    Settlement.register(bus);
    Guild.register(bus, BLOCKS, ITEMS);

    ENTITIES.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
  }
}
