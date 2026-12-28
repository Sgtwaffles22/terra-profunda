package descent.industry;

import static descent.industry.Industry.*;
import static descent.industry.Industry.Kind.*;

import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

final class Town {
  static void claim(Works w, ServerPlayer p) {
    if (w.owner == null && p.mayBuild()) {
      var home = Links.settlement(p.serverLevel(), w.getBlockPos());
      if (home == null && !net.neoforged.fml.ModList.get().isLoaded("descent_inhabitants")) {
        w.status = "Requires Inhabitants";
        return;
      }
      if (home == null) {
        w.status = "Place inside a settlement";
        return;
      }
      w.owner = p.getUUID();
      w.town = home;
      w.status = "16 stone bricks + 4 iron ingots + 6 bread";
      w.setChanged();
    }
    if (w.town != null) RailLog.town(p, w);
  }

  static void price(ServerLevel l, BlockPos home, MerchantOffers offers) {
    var yard = Transit.store(l, home.offset(5, 0, -1), BUILDERS_YARD);
    int supply =
        yard == null ? 0 : yard.depth + (yard.stock.getStackInSlot(2).getCount() >= 6 ? 1 : 0);
    for (var o : offers)
      if (o.getBaseCostA().is(Items.EMERALD))
        o.setSpecialPriceDiff(Math.max(1 - o.getBaseCostA().getCount(), o.getUses() / 2 - supply));
  }

  static void build(ServerLevel l, Works w) {
    var s = w.stock;
    var at = w.getBlockPos();
    w.active(false);
    if (w.owner == null || w.town == null) return;
    if (w.depth >= 3) {
      w.status = "District complete";
      return;
    }
    if (s.getStackInSlot(0).getCount() < 16
        || s.getStackInSlot(1).getCount() < 4
        || s.getStackInSlot(2).getCount() < 6) {
      w.status = "Stage " + w.depth + "/3 • Load 16 stone bricks, 4 iron, 6 bread";
      return;
    }
    if (!(l.getPlayerByUUID(w.owner) instanceof ServerPlayer p) || !p.mayBuild()) {
      w.status = "Wait for builder's sponsor";
      return;
    }
    if (!l.getEntitiesOfClass(
            Mob.class, new AABB(w.town).inflate(16), m -> m instanceof Links.Raider a && a.boss())
        .isEmpty()) {
      w.status = "Defeat the factory guardian";
      return;
    }
    var crew =
        l.getEntitiesOfClass(
            Mob.class,
            new AABB(w.town).inflate(23),
            c -> c.isAlive() && c instanceof Links.Resident r && r.job() == 11);
    if (crew.isEmpty() && w.depth > 0) {
      w.status = "A construction worker is needed";
      return;
    }
    var dir = w.getBlockState().getValue(FACE);
    var site = at.relative(dir, 2 + w.depth * 3);
    Map<BlockPos, Block> plan = new LinkedHashMap<>();
    for (int dx = -1; dx <= 1; dx++)
      for (int dz = -1; dz <= 1; dz++) {
        var b = site.offset(dx, 0, dz);
        plan.put(b.above(3), dx == 0 && dz == 0 ? Railway.lamp.get() : Blocks.CUT_COPPER);
        if (Math.abs(dx * dz) == 1)
          for (int y = 0; y < 3; y++) plan.put(b.above(y), Blocks.STONE_BRICKS);
      }
    plan.put(site, block(new Kind[] {WAREHOUSE, CRUSHER, INDUSTRIAL_SMELTER}[w.depth]));
    for (var b : plan.keySet())
      if (!l.hasChunkAt(b)
          || !l.getWorldBorder().isWithinBounds(b)
          || !l.mayInteract(p, b)
          || !l.isEmptyBlock(b)
          || !l.getEntitiesOfClass(LivingEntity.class, new AABB(b)).isEmpty()) {
        w.status = "Clear site " + b.toShortString();
        w.wake(100);
        return;
      }
    var door = site.relative(dir.getClockWise());
    var resident =
        Links.mob(
            new String[] {"construction_worker", "quartermaster", "industrial_engineer"}[w.depth],
            l);
    if (!(resident instanceof Links.Resident citizen)) return;
    resident.moveTo(door, 0, 0);
    citizen.settle(w.town);
    if (!l.noCollision(resident) || !l.getBlockState(door.below()).isSolid()) {
      w.status = "Clear the entrance";
      return;
    }
    if (!crew.isEmpty()) {
      var worker = crew.getFirst();
      worker.getLookControl().setLookAt(site.getX(), site.getY(), site.getZ());
      worker.swing(InteractionHand.MAIN_HAND);
      if (w.heat++ < 3) {
        w.status = "Building";
        w.active(true);
        w.setChanged();
        w.wake(20);
        return;
      }
    }
    if (!l.addFreshEntity(resident)) return;
    plan.forEach((pos, b) -> l.setBlock(pos, b.defaultBlockState(), 3));
    s.extractItem(0, 16, false);
    s.extractItem(1, 4, false);
    s.extractItem(2, 6, false);
    w.heat = 0;
    w.depth++;
    w.setChanged();
    w.active(true);
    w.wake(40);
    w.status = "Stage " + w.depth + "/3 • Resident arrived";
    say(p, w.status);
    Links.note(p, "builder");
    RailLog.town(p, w);
  }
}
