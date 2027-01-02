package terra.mixin;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.ResourceOrTagArgument;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import terra.BiomeSearch;

/** Both command names resolve to this method after permission and registry checks. */
@Mixin(LocateCommand.class)
abstract class BiomeLocateMixin {
  @Inject(method = "locateBiome", at = @At("HEAD"), cancellable = true)
  private static void terra$locate(CommandSourceStack source, ResourceOrTagArgument.Result<Biome> target,
      CallbackInfoReturnable<Integer> result) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
    Integer accepted = BiomeSearch.request(source, target);
    if (accepted != null) result.setReturnValue(accepted);
  }
}
