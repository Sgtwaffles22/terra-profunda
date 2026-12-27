package descent.mixin;

import descent.api.NetherRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ServerPlayer.class)
abstract class RespawnMixin {
  @Redirect(
      method = "findRespawnAndUseSpawnBlock",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/BedBlock;canSetSpawn(Lnet/minecraft/world/level/Level;)Z"))
  private static boolean descent$checkBed(
      Level level,
      ServerLevel world,
      BlockPos pos,
      float angle,
      boolean forced,
      boolean keepCharge) {
    return !NetherRegion.underground(level, pos) && BedBlock.canSetSpawn(level);
  }

  @Redirect(
      method = "findRespawnAndUseSpawnBlock",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/world/level/block/RespawnAnchorBlock;canSetSpawn(Lnet/minecraft/world/level/Level;)Z"))
  private static boolean descent$checkAnchor(
      Level level,
      ServerLevel world,
      BlockPos pos,
      float angle,
      boolean forced,
      boolean keepCharge) {
    return NetherRegion.underground(level, pos) || RespawnAnchorBlock.canSetSpawn(level);
  }
}
