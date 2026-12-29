package descent;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;

@Mod("descent")
public final class Descent {
  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("descent");
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("descent");
  public static DeferredBlock<Block> PRISM;
  private static final List<DeferredBlock<Block>> ORES = new ArrayList<>();

  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "descent");
  // Transient so logging in underground or respawning is not itself a crossing.
  static final java.util.function.Supplier<AttachmentType<Boolean>> WAS_BELOW =
      ATTACHMENTS.register("was_below", () -> AttachmentType.builder(() -> false).build());

  public static Block ore(int n) {
    return ORES.get(n).get();
  }

  private static void mineral(String id) {
    var ore =
        BLOCKS.registerSimpleBlock(
            id + "_ore",
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)
                .strength(4.5f, 5)
                .requiresCorrectToolForDrops()
                .lightLevel(s -> 3));
    ORES.add(ore);
    ITEMS.registerSimpleBlockItem(ore);
    ITEMS.registerSimpleItem(id + "_shard", new Item.Properties());
  }

  public Descent(IEventBus bus, ModContainer container) {
    if (FMLEnvironment.dist == Dist.CLIENT) {
      VerticalRender.register(container);
      descent.client.ViewScreen.register(bus, container);
      descent.client.GearClient.register(bus);
    }
    if (Boolean.getBoolean("descent.performanceLog")) PerformanceLog.register();
    var sources = DeferredRegister.create(Registries.BIOME_SOURCE, "descent");
    sources.register("strata", () -> Strata.CODEC);
    sources.register(bus);
    PRISM =
        BLOCKS.registerSimpleBlock(
            "opal_prism",
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).lightLevel(s -> 14));
    ITEMS.registerSimpleBlockItem(PRISM);
    mineral("verdite");
    mineral("violet_opal");
    mineral("rime");
    mineral("bloodstone");
    mineral("ghostglass");
    mineral("sunheart");
    mineral("echo_opal");
    descent.gear.Equipment.register(bus, ITEMS, BLOCKS);
    ATTACHMENTS.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
    DescentTab.register(bus, ITEMS);

    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, MobBridge::potential);
    NeoForge.EVENT_BUS.addListener(Descent::tick);
    NeoForge.EVENT_BUS.addListener(OreBridge::reload);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BiomeBridge::start);
    NeoForge.EVENT_BUS.addListener(LocateCommand::register);
  }

  private static void tick(PlayerTickEvent.Post e) {
    if (e.getEntity() instanceof ServerPlayer p) {
      Gates.tick(p);
    }
  }
}
