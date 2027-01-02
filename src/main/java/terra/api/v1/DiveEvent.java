package terra.api.v1;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.neoforged.bus.api.Event;

/**
 * Terra Core v1. Posted on the NeoForge game bus on the logical client during
 * a deep-water camera tick with active dive effects and a loaded camera chunk.
 * Use the chunk only during dispatch. Do not request chunks or mutate the world.
 * Contributions are additive, independent of listener order.
 */
public final class DiveEvent extends Event {
  private final ChunkAccess chunk;
  private final BlockPos eye;
  private final int seaLevel;
  private boolean connected;
  private boolean suppressFade;

  /** For the provider. Consumers should subscribe to the event. */
  public DiveEvent(ChunkAccess chunk, BlockPos eye, int seaLevel, boolean connected) {
    this.chunk = chunk;
    this.eye = eye.immutable();
    this.seaLevel = seaLevel;
    this.connected = connected;
  }

  /** Loaded camera chunk. */
  public ChunkAccess chunk() { return chunk; }
  /** Camera block position. */
  public BlockPos eye() { return eye; }
  /** Local sea level in blocks. */
  public int seaLevel() { return seaLevel; }
  /** True for an open column or a connection identified by a listener. */
  public boolean connected() { return connected; }
  /** Count a flooded enclosure as ocean water for ambient calls and fading. */
  public void connectToOcean() { connected = true; }
  /** Clear only the depth fade for this tick, preserving ambient calls. */
  public void suppressFade() { suppressFade = true; }
  /** True if a listener requested suppression. */
  public boolean fadeSuppressed() { return suppressFade; }
}
