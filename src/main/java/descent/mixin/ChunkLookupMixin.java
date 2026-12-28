package descent.mixin;

import descent.Strata;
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
  private static final boolean descent$enabled =
      Boolean.parseBoolean(System.getProperty("descent.repeatLookups", "true"));

  // Only remember coordinates that received an ordinary FULL loading ticket
  // this tick. Never retain the chunk, its future, or any of its block entities.
  @Unique private long[] descent$recent;
  @Unique private int descent$tick;

  @Unique
  private static int descent$slot(int x, int z) {
    return (x & 15) | ((z & 15) << 4);
  }

  @Inject(method = "clearCache", at = @At("RETURN"))
  private void descent$clear(CallbackInfo ci) {
    if (descent$recent != null) Arrays.fill(descent$recent, ChunkPos.INVALID_CHUNK_POS);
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
  private void descent$repeat(
      int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> cir) {
    if (!load
        || status != ChunkStatus.FULL
        || descent$recent == null
        || descent$tick != level.getServer().getTickCount()) return;
    long key = ChunkPos.asLong(x, z);
    if (descent$recent[descent$slot(x, z)] != key || key == ChunkPos.INVALID_CHUNK_POS) return;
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
  private void descent$record(
      int x, int z, ChunkStatus status, boolean load, CallbackInfoReturnable<ChunkAccess> cir) {
    if (!descent$enabled
        || !load
        || status != ChunkStatus.FULL
        || !descent.Depth.supported(level.getMinBuildHeight())) return;
    int tick = level.getServer().getTickCount();
    if (descent$recent == null) {
      if (level.dimension() != Level.OVERWORLD
          || !(((ServerChunkCache) (Object) this).getGenerator().getBiomeSource()
              instanceof Strata)) return;
      descent$recent = new long[256];
      Arrays.fill(descent$recent, ChunkPos.INVALID_CHUNK_POS);
    } else if (descent$tick != tick) Arrays.fill(descent$recent, ChunkPos.INVALID_CHUNK_POS);
    descent$tick = tick;
    descent$recent[descent$slot(x, z)] = ChunkPos.asLong(x, z);
  }
}
