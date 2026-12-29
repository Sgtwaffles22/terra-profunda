package descenthorizons;

import com.seibel.distanthorizons.core.dataObjects.fullData.FullDataPointIdMap;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.chunk.IChunkWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IBiomeWrapper;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;

/** Exact, invocation-local lookups for one DH 3.5.0 chunk conversion. */
public final class LodLookups {
  private final int firstQuart;
  private final IBiomeWrapper[] cells;

  private IBlockStateWrapper[] water;

  private static final int SLOTS = 256;
  private final IBiomeWrapper[] biomes = new IBiomeWrapper[SLOTS];
  private final IBlockStateWrapper[] blocks = new IBlockStateWrapper[SLOTS];
  private final int[] ids = new int[SLOTS];
  private FullDataPointIdMap owner;

  public LodLookups(int bottom, int top) {
    firstQuart = QuartPos.fromBlock(bottom);
    // The builder also queries the exclusive top to start each column's air span.
    cells = new IBiomeWrapper[(QuartPos.fromBlock(top) - firstQuart + 1) * 16];
  }

  // Only DH's temporary chunks. A live LevelChunk may change during a conversion.
  // Verify the entire section. An old palette entry can survive after the last
  // air block was replaced, so a mixed palette needs a direct pass to prove it.
  public void checkWater(ProtoChunk chunk, IChunkWrapper wrapper) {
    var sections = chunk.getSections();
    if (chunk.getMinSection() != (firstQuart >> 2)) return;
    for (int i = 0; i < sections.length; ++i) {
      if (!uniformWater(sections[i])) continue;
      var state = wrapper.getBlockState(0, chunk.getMinBuildHeight() + (i << 4), 0);
      if (state == null || !state.isLiquid()) continue;
      if (water == null) water = new IBlockStateWrapper[sections.length];
      water[i] = state;
    }
  }

  public static boolean uniformWater(LevelChunkSection section) {
    if (section == null || section.hasOnlyAir() || section.getClass() != LevelChunkSection.class)
      return false;
    var source = Blocks.WATER.defaultBlockState();
    if (section.getBlockState(0, 0, 0) != source) return false;
    if (!section.maybeHas(state -> state != source)) return true;
    for (int y = 0; y < 16; y++)
      for (int z = 0; z < 16; z++)
        for (int x = 0; x < 16; x++)
          if (section.getBlockState(x, y, z) != source) return false;
    return true;
  }

  public IBlockStateWrapper waterAt(int y) {
    int index = (y >> 4) - (firstQuart >> 2);
    return water == null || index < 0 || index >= water.length ? null : water[index];
  }

  public IBiomeWrapper biome(IChunkWrapper chunk, int x, int y, int z) {
    // ChunkWrapper_neoforge.getBiome uses these exact three quart coordinates.
    // Keep a single vertical run contiguous. A missing entry still asks DH itself.
    int h = cells.length / 16;
    int q = QuartPos.fromBlock(y) - firstQuart;
    if (q < 0 || q >= h || (x | z) >>> 4 != 0) return chunk.getBiome(x, y, z);
    int i = (QuartPos.fromBlock(x) * 4 + QuartPos.fromBlock(z)) * h + q;
    var cached = cells[i];
    if (cached == null) cells[i] = cached = chunk.getBiome(x, y, z);
    return cached;
  }

  public int id(FullDataPointIdMap map, IBiomeWrapper biome, IBlockStateWrapper block) {
    // The builder appends to a single palette. Only reuse an ID for the same two
    // wrapper objects in that palette, after any per-position DH event overrides.
    if (owner == null) owner = map;
    if (map != owner || biome == null || block == null)
      return map.addIfNotPresentAndGetId(biome, block);
    int slot = (System.identityHashCode(biome) * 31 + System.identityHashCode(block)) & (SLOTS - 1);
    if (biomes[slot] == biome && blocks[slot] == block) return ids[slot];
    int id = map.addIfNotPresentAndGetId(biome, block);
    biomes[slot] = biome;
    blocks[slot] = block;
    ids[slot] = id;
    return id;
  }
}
