package descent.mixin;

import descent.Strata;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.placement.CountOnEveryLayerPlacement;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CountOnEveryLayerPlacement.class)
abstract class NetherPlacementMixin {
  @Shadow @Final private IntProvider count;

  @Unique
  private static final Set<String> descent$features =
      Set.of(
          "nether_sprouts",
          "crimson_forest_vegetation",
          "warped_forest_vegetation",
          "crimson_fungi",
          "warped_fungi",
          "small_basalt_columns",
          "large_basalt_columns",
          "delta");

  // Vanilla scans down from the surface again for each successive cave floor.
  // Sample each vertical slice once instead. Vanilla still applies its biome
  // filter and places each configured feature, including its placement checks.
  @Inject(method = "getPositions", at = @At("HEAD"), cancellable = true)
  private void descent$sampleFloors(
      PlacementContext ctx,
      RandomSource random,
      BlockPos origin,
      CallbackInfoReturnable<Stream<BlockPos>> result) {
    if (!(ctx.generator().getBiomeSource() instanceof Strata source)
        || !source.integrated
        || !descent.Depth.supported(ctx.getMinBuildHeight())
        || ctx.topFeature().isEmpty()) return;
    if (ctx.getLevel() instanceof descent.DistantWork.Region) {
      result.setReturnValue(Stream.empty());
      return;
    }
    var id =
        ctx.getLevel()
            .registryAccess()
            .registryOrThrow(Registries.PLACED_FEATURE)
            .getKey(ctx.topFeature().get());
    if (id == null
        || !id.getNamespace().equals("minecraft")
        || !descent$features.contains(id.getPath())) return;
    var chunk = ctx.getLevel().getChunk(origin);
    var positions = Stream.<BlockPos>builder();
    var pos = new BlockPos.MutableBlockPos();
    for (int top = source.top() - 1; top > ctx.getMinBuildHeight(); top -= 32) {
      int attempts = count.sample(random);
      for (int n = 0; n < attempts; n++) {
        int x = origin.getX() + random.nextInt(16), z = origin.getZ() + random.nextInt(16);
        boolean empty = descent$empty(chunk.getBlockState(pos.set(x, top, z)));
        for (int y = top; y > top - 32 && y > ctx.getMinBuildHeight(); y--) {
          BlockState floor = chunk.getBlockState(pos.set(x, y - 1, z));
          boolean next = descent$empty(floor);
          if (empty && !next && !floor.is(Blocks.BEDROCK)) positions.accept(new BlockPos(x, y, z));
          empty = next;
        }
      }
    }
    result.setReturnValue(positions.build());
  }

  @Unique
  private static boolean descent$empty(BlockState state) {
    return state.isAir() || state.is(Blocks.LAVA) || state.is(Blocks.WATER);
  }
}
