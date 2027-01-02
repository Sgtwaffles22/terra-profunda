package terra.mixin;

import terra.Strata;
import java.util.Arrays;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

// Resolve optional vanilla call sites even when Lithium replaces getChunk at priority 1000.
// Its replacement omits storeInCache, so no coordinates are recorded on that path.
@Mixin(value = ServerChunkCache.class, priority = 1100)
abstract class ChunkLookupMixin {
  @Shadow @Final public ServerLevel level;

  @Shadow
  private ChunkHolder getVisibleChunkIfPresent(long key) {
    throw new AssertionError();
  }

  @Shadow
  private void storeInCache(long key, ChunkAccess chunk, ChunkStatus status) {
    throw new AssertionError();
  }

  @Unique
  private static final boolean terra$enabled =
      Boolean.parseBoolean(System.getProperty("terra.repeatLookups", "true"));

  // Only remember coordinates that received an ordinary FULL loading ticket
  // this tick. Never retain the chunk, its future, or any of its block entities.
  @Unique private long[] terra$recent;
  @Unique private int terra$tick;

  @Unique
  private static int terra$slot(int x, int z) {
    return (x & 15) | ((z & 15) << 4);
  }

  @Inject(method = "clearCache", at = @At("RETURN"))
  private void terra$clear(CallbackInfo ci) {
    if (terra$recent != null) Arrays.fill(terra$recent, ChunkPos.INVALID_CHUNK_POS);
  }

  // After thread handoff and the vanilla four-entry cache. Always defer to NeoForge during loads.
  @Inject(
      method = "getChunk",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerChunkCache;getVisibleChunkIfPresent(J)Lnet/minecraft/server/level/ChunkHolder;"),
      cancellable = true,
      require = 0)
  private void terra$repeat(
      int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> cir) {
    if (!load
        || status != ChunkStatus.FULL
        || terra$recent == null
        || terra$tick != level.getServer().getTickCount()) return;
    long key = ChunkPos.asLong(x, z);
    if (terra$recent[terra$slot(x, z)] != key || key == ChunkPos.INVALID_CHUNK_POS) return;
    var holder = getVisibleChunkIfPresent(key);
    if (holder != null
        && holder.currentlyLoading == null
        && holder.getChunkIfPresent(status) instanceof LevelChunk chunk) {
      storeInCache(key, chunk, status);
      cir.setReturnValue(chunk);
    }
  }

  // Record only after the original load path completed successfully.
  @Inject(
      method = "getChunk",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lnet/minecraft/server/level/ServerChunkCache;storeInCache(JLnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/chunk/status/ChunkStatus;)V",
              shift = At.Shift.AFTER),
      require = 0)
  private void terra$record(
      int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> cir) {
    if (!terra$enabled
        || !load
        || status != ChunkStatus.FULL
        || !terra.Depth.supported(level.getMinBuildHeight())) return;
    int tick = level.getServer().getTickCount();
    if (terra$recent == null) {
      if (level.dimension() != Level.OVERWORLD
          || !(((ServerChunkCache) (Object) this).getGenerator().getBiomeSource()
              instanceof Strata)) return;
      terra$recent = new long[256];
      Arrays.fill(terra$recent, ChunkPos.INVALID_CHUNK_POS);
    } else if (terra$tick != tick) Arrays.fill(terra$recent, ChunkPos.INVALID_CHUNK_POS);
    terra$tick = tick;
    terra$recent[terra$slot(x, z)] = ChunkPos.asLong(x, z);
  }
}
