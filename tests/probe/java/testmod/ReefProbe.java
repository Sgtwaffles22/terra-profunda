package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;

final class ReefProbe {
  static void check(ServerLevel l) {
    boolean expanded = Boolean.getBoolean("descentprobe.beyond");
    require(
        l.getMinBuildHeight() == (expanded ? -2032 : -2000)
            && l.getSectionsCount() == (expanded ? 147 : 145),
        "height");
    require(
        l.getRecipeManager().byKey(ResourceLocation.parse("descent:mill_echo_opal")).isPresent()
            == (ModulesProbe.has("industry") && net.neoforged.fml.ModList.get().isLoaded("create")),
        "conditional milling");
    if (!expanded) return;
    int crystals = 0, passages = 0, ore = 0, crossings = 0;
    for (int cx = -1; cx <= 1; cx++)
      for (int cz = -1; cz <= 1; cz++) {
        var c = l.getChunk(cx, cz);
        for (int x = 0; x < 16; x++)
          for (int z = 0; z < 16; z++) {
            for (int y = -2032; y <= -1997; y++) {
              var state = c.getSection(c.getSectionIndex(y)).getBlockState(x, y & 15, z);
              if (y == -2032) require(state.is(Blocks.BEDROCK), "floor breach");
              if (y >= -2028) require(!state.is(Blocks.BEDROCK), "divider");
              if (y == -2000 && state.isAir()) crossings++;
              if (y < -2000 && state.isAir()) passages++;
              if (state.is(Descent.PRISM.get())) crystals++;
              if (state.is(Descent.ore(6))) ore++;
            }
          }
      }
    require(
        crystals > 0 && passages > 20000 && ore > 0 && crossings > 0,
        "missing reef " + crystals + " " + passages + " " + ore + " " + crossings);
    require(
        l.getRecipeManager().byKey(ResourceLocation.parse("descent:resonant_heart")).isPresent()
            == ModulesProbe.has("exploration"),
        "upgrade recipe");
    System.out.println(
        "PROBE reef 2304 floor columns, crystals "
            + crystals
            + ", open "
            + passages
            + ", ore "
            + ore
            + ", crossings "
            + crossings);
  }
}

final class ReefRideProbe {
  static void descend(ServerLevel l, ServerPlayer p, BlockPos car) {
    if (l.getMinBuildHeight() != Depth.BEYOND) return;
    p.moveTo(Vec3.atBottomCenterOf(car.above()));
    String reason = Lift.board(p, car, -1);
    require(reason == null && p.getVehicle() instanceof Lift, "reef lift " + reason);
    var lift = (Lift) p.getVehicle();
    for (int i = 0; i < 400 && p.isPassenger(); i++) {
      lift.tickCount++;
      lift.tick();
    }
    require(
        !p.isPassenger() && p.blockPosition().equals(car.atY(Vault.LANDING + 1)),
        "reef landing " + p.blockPosition());
    var active = Vault.RESONANT.get();
    var hand = InteractionHand.MAIN_HAND;
    p.getCooldowns().removeCooldown(active);
    p.getCooldowns().removeCooldown(Vault.HEART.get());
    p.setItemInHand(hand, new ItemStack(active));
    active.use(l, p, hand);
    require(
        p.getCooldowns().isOnCooldown(active)
            && p.getCooldowns().isOnCooldown(Vault.HEART.get())
            && p.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SPEED),
        "attunement");
    System.out.println(
        "PROBE generated vault descended to "
            + p.blockPosition()
            + " Resonant Heart and shared cooldown");
  }
}
