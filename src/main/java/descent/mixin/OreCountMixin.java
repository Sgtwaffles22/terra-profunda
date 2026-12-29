package descent.mixin;

import descent.DeepOres;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CountPlacement.class)
public interface OreCountMixin extends DeepOres.CountSampler {
  @Invoker("count")
  int descent$count(RandomSource random, BlockPos point);
}
