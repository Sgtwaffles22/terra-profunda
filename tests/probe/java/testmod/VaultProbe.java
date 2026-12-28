package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.placement.*;
import net.minecraft.world.phys.*;

final class VaultProbe {
  static void tap(ServerLevel l, ServerPlayer p, BlockPos b) {
    var hit = new BlockHitResult(Vec3.atCenterOf(b), Direction.UP, b, false);
    require(l.getBlockState(b).useWithoutItem(l, p, hit).consumesAction(), "seal " + b);
  }

  static BlockPos find(ServerLevel l) {
    var id = ResourceLocation.parse("descent:abyss_vault");
    var type = l.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id);
    var rule =
        (RandomSpreadStructurePlacement)
            l.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(id).placement();
    for (int n = 0; n < 10; n++) {
      var cp = rule.getPotentialStructureChunk(l.getSeed(), rule.spacing() * n, 0);
      var start =
          l.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(type);
      if (start == null || !start.isValid()) continue;
      var ctx = StructurePieceSerializationContext.fromLevel(l);
      var saved = StructureStart.loadStaticStart(ctx, start.createTag(ctx, cp), l.getSeed());
      require(
          saved != null && saved.getBoundingBox().equals(start.getBoundingBox()),
          "vault persistence");
      return start.getBoundingBox().getCenter().atY(Vault.FLOOR + 1);
    }
    throw new AssertionError("missing vault");
  }

  static void check(ServerLevel l, ServerPlayer p) {
    var b = find(l);
    var car = b.south(4);
    require(
        l.getBlockState(car).getBlock() instanceof LiftStation
            && l.getBlockState(car.atY(Vault.ENTRY - 1)).getBlock() instanceof LiftStation,
        "vault stations");
    for (int y = car.getY(); y <= Vault.ENTRY + 1; y++)
      require(l.getBlockState(car.north().atY(y)).isAir(), "vault shaft " + y);
    for (int y = Vault.FLOOR + 1; y < Vault.FLOOR + 7; y++)
      for (int x = -6; x <= 6; x++)
        for (int z = -6; z <= 6; z++)
          require(l.getFluidState(b.offset(x, 0, z).atY(y)).isEmpty(), "flood");
    var old = p.position();
    var hand = p.getMainHandItem();
    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    p.setShiftKeyDown(false);
    p.moveTo(Vec3.atBottomCenterOf(car.atY(Vault.ENTRY)));
    String result = Lift.board(p, car.atY(Vault.ENTRY - 1), -1);
    require(result == null && p.getVehicle() instanceof Lift, "lobby lift " + result);
    var cabin = (Lift) p.getVehicle();
    for (int tick = 0; tick < 500 && p.isPassenger(); tick++) {
      cabin.tickCount++;
      cabin.tick();
    }
    require(
        !p.isPassenger() && p.blockPosition().equals(car.above()),
        "vault ride " + p.blockPosition());
    System.out.println("PROBE rode generated glass lift into the vault");
    p.moveTo(Vec3.atBottomCenterOf(b.south()));
    var chart =
        new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:survey_chart")));
    p.setShiftKeyDown(false);
    p.setItemInHand(InteractionHand.MAIN_HAND, chart);
    var map = chart.use(l, p, InteractionHand.MAIN_HAND).getObject();
    require(
        map.is(Items.FILLED_MAP) && map.getHoverName().getString().contains("-1936"),
        "vault chart");
    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    tap(l, p, b.west(4));
    tap(l, p, b.east(4));
    require(l.getBlockState(b).getValue(Vault.Seal.MARK) == 0, "reset");
    tap(l, p, b.west(4));
    tap(l, p, b.north(4));
    tap(l, p, b.east(4));
    tap(l, p, b);
    var guest =
        new ServerPlayer(
            l.getServer(),
            l,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Visitor"),
            ClientInformation.createDefault());
    guest.connection = p.connection;
    tap(l, guest, b);
    require(guest.getInventory().countItem(Vault.HEART.get()) == 0, "claimed twice");
    require(
        l.getBlockState(b).getValue(Vault.Seal.MARK) == 4
            && p.getInventory().countItem(Vault.HEART.get()) == 1,
        "one reward");
    var heart = new ItemStack(Vault.HEART.get());
    p.setItemInHand(InteractionHand.MAIN_HAND, heart);
    heart.use(l, p, InteractionHand.MAIN_HAND);
    require(
        p.getCooldowns().isOnCooldown(Vault.HEART.get())
            && p.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE),
        "ward");
    ReefRideProbe.descend(l, p, car);
    p.setItemInHand(InteractionHand.MAIN_HAND, hand);
    p.moveTo(old);
    System.out.println(
        "PROBE dry vault, lift, wrong and correct chords, single reward and cooldown " + b);
  }
}
