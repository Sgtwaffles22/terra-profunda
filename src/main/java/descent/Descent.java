package descent;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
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
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.*;

@Mod("descent")
public final class Descent {
  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("descent");
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("descent");
  static final DeferredBlock<LiftStation> STATION =
      BLOCKS.registerBlock(
          "lift_station",
          LiftStation::new,
          BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).lightLevel(s -> 6));
  static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, "descent");
  public static final DeferredHolder<EntityType<?>, EntityType<Lift>> LIFT =
      ENTITIES.register(
          "lift",
          () ->
              EntityType.Builder.<Lift>of(Lift::new, MobCategory.MISC)
                  .sized(.98f, .25f)
                  .noSummon()
                  .clientTrackingRange(8)
                  .updateInterval(1)
                  .build("descent:lift"));
  private static final List<DeferredBlock<Block>> ORES = new ArrayList<>();

  private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
      DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "descent");
  // Transient so logging in underground or respawning is not itself a crossing.
  static final java.util.function.Supplier<AttachmentType<Boolean>> WAS_BELOW =
      ATTACHMENTS.register("was_below", () -> AttachmentType.builder(() -> false).build());

  public static Block ore(int n) {
    return ORES.get(n).get();
  }

  private static void mineral(String id, Holder<MobEffect> effect, int seconds, int level) {
    var ore =
        BLOCKS.registerSimpleBlock(
            id + "_ore",
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)
                .strength(4.5f, 5)
                .requiresCorrectToolForDrops()
                .lightLevel(s -> 3));
    ORES.add(ore);
    ITEMS.registerSimpleBlockItem(ore);
    ITEMS.registerSimpleItem(
        id + "_shard",
        new Item.Properties()
            .food(
                new FoodProperties.Builder()
                    .alwaysEdible()
                    .effect(() -> new MobEffectInstance(effect, 20 * seconds, level - 1), 1f)
                    .build()));
  }

  public Descent(IEventBus bus, ModContainer container) {
    if (FMLEnvironment.dist == Dist.CLIENT) {
      VerticalRender.register(container);
      descent.client.ViewScreen.register(bus, container);
      descent.client.CreatureRenderers.register(bus);
      descent.client.CabinRenderer.register(bus);
    }
    if (Boolean.getBoolean("descent.performanceLog")) PerformanceLog.register();
    var sources = DeferredRegister.create(Registries.BIOME_SOURCE, "descent");
    sources.register("strata", () -> Strata.CODEC);
    sources.register(bus);
    Refuge.register(bus);
    Settlement.register(bus);
    Vault.register(bus, BLOCKS, ITEMS);
    Guild.register(bus, BLOCKS, ITEMS);
    Wildlife.register(bus, BLOCKS, ITEMS);
    Denizens.register(bus, ITEMS);
    ExpeditionGear.register(ITEMS);
    FieldGuide.register(ITEMS, ATTACHMENTS);
    Journal.register(ATTACHMENTS);
    mineral("verdite", MobEffects.NIGHT_VISION, 120, 1);
    mineral("violet_opal", MobEffects.DIG_SPEED, 75, 2);
    mineral("rime", MobEffects.FIRE_RESISTANCE, 90, 1);
    mineral("bloodstone", MobEffects.DAMAGE_BOOST, 45, 1);
    mineral("ghostglass", MobEffects.DAMAGE_RESISTANCE, 45, 1);
    mineral("sunheart", MobEffects.REGENERATION, 12, 2);
    mineral("echo_opal", MobEffects.DAMAGE_RESISTANCE, 30, 2);
    ITEMS.registerSimpleBlockItem(STATION);
    Railway.register(bus, BLOCKS, ITEMS);
    Industry.register(bus, BLOCKS, ITEMS);
    LiftWorks.register(bus, BLOCKS, ITEMS);
    ENTITIES.register(bus);
    ATTACHMENTS.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
    DescentTab.register(bus, ITEMS);
    NeoForge.EVENT_BUS.addListener(Descent::spawn);
    NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, MobBridge::potential);
    NeoForge.EVENT_BUS.addListener(Descent::tick);
    NeoForge.EVENT_BUS.addListener(OreBridge::reload);
    NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BiomeBridge::start);
    NeoForge.EVENT_BUS.addListener(LocateCommand::register);
  }

  private static void tick(PlayerTickEvent.Post e) {
    if (e.getEntity() instanceof ServerPlayer p) {
      Gates.tick(p);
      FieldGuide.retry(p);
      Journal.track(p);
    }
  }

  private static void spawn(FinalizeSpawnEvent e) {
    var m = e.getEntity();
    if (e.getSpawnType() != MobSpawnType.NATURAL
        || m.getBlockY() >= -64
        || m.getType().getCategory() != MobCategory.MONSTER
        || !Gates.active(e.getLevel().getLevel())) return;
    int b = Strata.band(m.getBlockY());
    var hp = m.getAttribute(Attributes.MAX_HEALTH);
    if (hp != null) {
      hp.setBaseValue(hp.getBaseValue() * (1.10 + 0.09 * b));
      m.setHealth(m.getMaxHealth());
    }
    var attack = m.getAttribute(Attributes.ATTACK_DAMAGE);
    if (attack != null) attack.setBaseValue(attack.getBaseValue() + 0.5 * (b + 1));
    if (m.getRandom().nextInt(8) == 0) {
      m.setCustomName(
          Component.translatable("descent.champion." + b, m.getType().getDescription()));
      var scale = m.getAttribute(Attributes.SCALE);
      if (scale != null) scale.setBaseValue(1.12);
      m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 2400, 0));
    }
  }
}
