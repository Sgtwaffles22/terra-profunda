package descent.creatures;

import descent.*;
import descent.api.Links;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.registries.*;

@Mod("descent_creatures")
public final class CreaturesMod {
  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("descent");
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("descent");
  static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, "descent");

  public CreaturesMod(IEventBus bus) {
    if (FMLEnvironment.dist == Dist.CLIENT)
      descent.creatures.client.CreatureRenderers.register(bus);
    Wildlife.register(bus, BLOCKS, ITEMS);
    Links.bloom = Wildlife.BLOOM::get;
    Denizens.register(bus, ITEMS);
    Raiders.register(bus, ITEMS);
    NeoForge.EVENT_BUS.addListener(CreaturesMod::spawn);
    NeoForge.EVENT_BUS.addListener(
        (net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
          if (e.getEntity() instanceof Invader i
              && i.colossus()
              && e.getSource().getEntity() instanceof ServerPlayer p)
            Links.note(p, "iron_colossus");
        });

    ENTITIES.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
  }

  private static void spawn(FinalizeSpawnEvent e) {
    var m = e.getEntity();
    if (e.getSpawnType() != MobSpawnType.NATURAL
        || m.getBlockY() >= -64
        || m.getType().getCategory() != MobCategory.MONSTER
        || !Gates.active(e.getLevel().getLevel())) return;
    int b =
        ((Strata) e.getLevel().getLevel().getChunkSource().getGenerator().getBiomeSource())
            .bandAt(m.getBlockY());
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
