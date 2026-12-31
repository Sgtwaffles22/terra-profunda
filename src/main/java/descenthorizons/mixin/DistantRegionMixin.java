package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.DhLitWorldGenRegion_neoforge;
import descent.Depth;
import descent.DistantWork;
import net.minecraft.world.level.chunk.ImposterProtoChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DhLitWorldGenRegion_neoforge.class, remap = false)
abstract class DistantRegionMixin implements DistantWork.Region {
  // DH can ask for the same loaded neighbour thousands of times in one surface
  // or feature pass. Each new wrapper otherwise initializes 147 unused sections.
  // Scope reuse to this region's constructing worker and the exact live chunk.
  @Unique private final long descentHorizons$owner = Thread.currentThread().threadId();
  @Unique private ImposterProtoChunk descentHorizons$lastRead;

  @WrapOperation(
      method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
      at = @At(value = "NEW", target = "net/minecraft/world/level/chunk/ImposterProtoChunk"),
      require = 0)
  private ImposterProtoChunk descentHorizons$reader(
      LevelChunk chunk, boolean writable, Operation<ImposterProtoChunk> original) {
    if (writable || Thread.currentThread().threadId() != descentHorizons$owner
        || chunk.getClass() != LevelChunk.class)
      return original.call(chunk, writable);
    var last = descentHorizons$lastRead;
    if (last != null && last.getWrapped() == chunk) return last;
    var fresh = original.call(chunk, false);
    if (fresh.getClass() == ImposterProtoChunk.class && Depth.matches(chunk.getLevel()))
      descentHorizons$lastRead = fresh;
    return fresh;
  }
}
