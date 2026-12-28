package descent.industry;

import descent.*;
import descent.api.Links;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.*;

@Mod("descent_industry")
public final class IndustryMod {
  private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("descent");
  private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("descent");
  static final DeferredRegister<EntityType<?>> ENTITIES =
      DeferredRegister.create(Registries.ENTITY_TYPE, "descent");
  static final DeferredBlock<LiftStation> STATION =
      BLOCKS.registerBlock(
          "lift_station",
          LiftStation::new,
          BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).lightLevel(s -> 6));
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
  static final boolean CREATE = net.neoforged.fml.ModList.get().isLoaded("create");

  public IndustryMod(IEventBus bus) {
    if (FMLEnvironment.dist == Dist.CLIENT) descent.industry.client.CabinRenderer.register(bus);
    Links.transport =
        new Links.Transport() {
          public void dispatch(ServerPlayer p, net.minecraft.core.BlockPos home, int job) {
            var l = p.serverLevel();
            var at = home.north(16).above(3);
            if (p.isShiftKeyDown()
                && l.hasChunkAt(at.east())
                && l.getBlockState(at.east()).is(Industry.block(Industry.Kind.DEPOT)))
              at = at.east();
            var station = Transit.store(l, at, Industry.Kind.DEPOT);
            if (job == 8
                && station != null
                && p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at)) < 49)
              Transit.dispatch(station, p);
            else if (job == 10 && station != null) {
              Transit.dispatch(station, null);
              Industry.say(p, station.status);
            } else if (job == 11) {
              var yard = Transit.store(l, home.offset(5, 0, -1), Industry.Kind.BUILDERS_YARD);
              if (yard != null) {
                Town.claim(yard, p);
                yard.wake(1);
                Industry.say(p, yard.status);
              }
            } else
              Industry.say(
                  p,
                  "Depot "
                      + at.toShortString()
                      + " • Freight in "
                      + ((600 - l.getGameTime() % 600 + 19) / 20)
                      + " s");
          }

          public void price(
              net.minecraft.server.level.ServerLevel l,
              net.minecraft.core.BlockPos home,
              net.minecraft.world.item.trading.MerchantOffers offers) {
            Town.price(l, home, offers);
          }

          public net.minecraft.world.level.block.state.BlockState track(
              net.minecraft.world.level.block.state.BlockState s) {
            return CreateWinch.track(s);
          }

          public net.minecraft.world.level.block.state.BlockState outlet(
              net.minecraft.world.level.block.state.BlockState s) {
            return CreateWinch.outlet(s);
          }

          public void station(
              net.minecraft.world.level.WorldGenLevel level,
              net.minecraft.core.BlockPos pos,
              boolean dir) {
            CreateWinch.station(level, pos, dir);
          }
        };
    ITEMS.registerSimpleBlockItem(STATION);
    Railway.register(bus, BLOCKS, ITEMS);
    Industry.register(bus, BLOCKS, ITEMS);
    LiftWorks.register(bus, BLOCKS, ITEMS);

    ENTITIES.register(bus);
    BLOCKS.register(bus);
    ITEMS.register(bus);
  }
}
