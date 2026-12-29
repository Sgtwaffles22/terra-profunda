package descenthorizons.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.seibel.distanthorizons.common.wrappers.chunk.ChunkWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.FullDataPointIdMap;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.transformers.LodDataBuilder;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IBiomeWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.ILevelWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.misc.IMutableBlockPosWrapper;
import net.minecraft.world.level.chunk.ProtoChunk;
import descent.Depth;
import descenthorizons.LodLookups;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leave DH's column loop, lighting, events and scan bounds entirely intact. */
@Mixin(value = LodDataBuilder.class, remap = false)
abstract class LodBiomeMixin {
  @Inject(method = "createFromChunk", at = @At("HEAD"))
  private static void descentHorizons$begin(
      ILevelWrapper level,
      IChunkWrapper chunk,
      CallbackInfoReturnable<FullDataSourceV2> callback,
      @Share("lodLookups") LocalRef<LodLookups> local) {
    if (chunk.getClass() == ChunkWrapper_neoforge.class
        && level.getWrappedMcObject() instanceof Level world
        && Level.OVERWORLD.equals(world.dimension())
        && Depth.supported(world.getMinBuildHeight())
        && Depth.matches(world)) {
      var cache = new LodLookups(world.getMinBuildHeight(), world.getMaxBuildHeight());
      var access = ((ChunkWrapper_neoforge) chunk).getChunk();
      if (access.getClass() == ProtoChunk.class) cache.checkWater((ProtoChunk) access, chunk);
      local.set(cache);
    }
  }

  @Redirect(
      method = "createFromChunk",
      at = @At(value = "INVOKE",
          target = "Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;getBlockState(IIILcom/seibel/distanthorizons/core/wrapperInterfaces/misc/IMutableBlockPosWrapper;Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;)Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;"))
  private static IBlockStateWrapper descentHorizons$block(
      IChunkWrapper chunk, int x, int y, int z, IMutableBlockPosWrapper pos, IBlockStateWrapper last,
      @Share("lodLookups") LocalRef<LodLookups> local) {
    var cache = local.get();
    var water = cache == null ? null : cache.waterAt(y);
    if (water != null && (x | z) >>> 4 == 0) return water;
    return chunk.getBlockState(x, y, z, pos, last);
  }

  @Redirect(
      method = "createFromChunk",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/wrapperInterfaces/chunk/IChunkWrapper;getBiome(III)Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/IBiomeWrapper;"))
  private static IBiomeWrapper descentHorizons$biome(
      IChunkWrapper chunk, int x, int y, int z, @Share("lodLookups") LocalRef<LodLookups> local) {
    var cache = local.get();
    return cache == null ? chunk.getBiome(x, y, z) : cache.biome(chunk, x, y, z);
  }

  @Redirect(
      method = "createFromChunk",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/seibel/distanthorizons/core/dataObjects/fullData/FullDataPointIdMap;addIfNotPresentAndGetId(Lcom/seibel/distanthorizons/core/wrapperInterfaces/world/IBiomeWrapper;Lcom/seibel/distanthorizons/core/wrapperInterfaces/block/IBlockStateWrapper;)I"))
  private static int descentHorizons$palette(
      FullDataPointIdMap map,
      IBiomeWrapper biome,
      IBlockStateWrapper block,
      @Share("lodLookups") LocalRef<LodLookups> local) {
    var cache = local.get();
    return cache == null ? map.addIfNotPresentAndGetId(biome, block) : cache.id(map, biome, block);
  }
}
