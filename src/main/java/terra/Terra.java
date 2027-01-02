package terra;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod("terra")
public final class Terra {
  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "terra");
  // Transient so logging in underground or respawning is not itself a crossing.
  static final java.util.function.Supplier<AttachmentType<Boolean>> WAS_BELOW =
      ATTACHMENTS.register("was_below", () -> AttachmentType.builder(() -> false).build());

  public Terra(IEventBus bus, ModContainer container) {
    if (FMLEnvironment.dist == Dist.CLIENT) {
      VerticalRender.register(container);
      terra.client.ViewScreen.register(bus, container);
    }
    if (Boolean.getBoolean("terra.performanceLog")) PerformanceLog.register();
    var sources = DeferredRegister.create(Registries.BIOME_SOURCE, "terra");
    sources.register("strata", () -> Strata.CODEC);
    sources.register(bus);
    ATTACHMENTS.register(bus);

    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, MobBridge::potential);
    NeoForge.EVENT_BUS.addListener(Terra::tick);
    NeoForge.EVENT_BUS.addListener(OreBridge::reload);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BiomeBridge::start);
    NeoForge.EVENT_BUS.addListener(LocateCommand::register);
    BiomeSearch.register();
    ServerWork.register();
  }

  private static void tick(PlayerTickEvent.Post e) {
    if (e.getEntity() instanceof ServerPlayer p) {
      Gates.tick(p);
    }
  }
}
