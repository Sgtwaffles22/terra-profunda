package testmod;

import static net.minecraft.world.level.block.Blocks.*;
import static testmod.Probe.require;

import descent.*;
import java.lang.reflect.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Exercise the real placement checks using disconnected protochunks, before any write. */
final class OpeningGuards {
  private final Class<?> type = Class.forName("descent.SurfaceOpenings$Cut");

  private final SurfaceOpenings.Site site = SurfaceOpenings.site(42, -4, -4, Geology.DEFAULT, 2);
  private final ChunkAccess[] chunks = new ChunkAccess[9];

  private OpeningGuards(ServerLevel level) throws ReflectiveOperationException {

    require(site != null, "missing test site");
    for (int i = 0; i < 9; i++) {
      var pos = new ChunkPos(site.owner().x + i % 3 - 1, site.owner().z + i / 3 - 1);
      var c =
          chunks[i] =
              new ProtoChunk(
                  pos,
                  UpgradeData.EMPTY,
                  level,
                  level.registryAccess().registryOrThrow(Registries.BIOME),
                  null);
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) for (int y = -76; y <= 78; y++) put(c, x, y, z, STONE);
      ((ProtoChunk) c)
          .setPersistedStatus(net.minecraft.world.level.chunk.status.ChunkStatus.CARVERS);
      Heightmap.primeHeightmaps(c, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG));
    }
  }

  private static void put(ChunkAccess c, int x, int y, int z, Block block) {
    c.getSection(c.getSectionIndex(y))
        .setBlockState(x & 15, y & 15, z & 15, block.defaultBlockState(), false);
  }

  private void at(int dx, int y, int dz, Block b) {
    put(chunks[4], site.x() + dx, y, site.z() + dz, b);
  }

  private Field field(String key) throws ReflectiveOperationException {
    var f = type.getDeclaredField(key);
    f.setAccessible(true);
    return f;
  }

  private Method method(String key) throws ReflectiveOperationException {
    var m = type.getDeclaredMethod(key);
    m.setAccessible(true);
    return m;
  }

  @SuppressWarnings("unchecked")
  private boolean accepts(BoundingBox piece) throws ReflectiveOperationException {
    var ctor = type.getDeclaredConstructor(SurfaceOpenings.Site.class, long.class, Geology.class);
    ctor.setAccessible(true);
    var cut = ctor.newInstance(site, 42L, Geology.DEFAULT);
    System.arraycopy(chunks, 0, (ChunkAccess[]) field("chunks").get(cut), 0, 9);
    if (piece != null) ((List<BoundingBox>) field("reserves").get(cut)).add(piece);
    method("outline").invoke(cut);
    return (boolean) method("measure").invoke(cut) && (boolean) method("joined").invoke(cut);
  }

  private void check() throws ReflectiveOperationException {
    int x = site.x(), z = site.z();
    var passage = new SurfaceOpenings.Passage(x, z, 78);
    for (int i = -1; i < 3; i++)
      for (int j = -1; j < 3; j++)
        for (int y : new int[] {-89, -88, 0, 78, 79})
          require(
              passage.contains(new BlockPos(x + i, y, z + j))
                  == (i >= 0 && i <= 1 && j >= 0 && j <= 1 && y >= -88 && y <= 78),
              "geode protection extent");
    require(accepts(null), "dry fixture did not fit");
    require(!accepts(new BoundingBox(x + 4, 65, z, x + 7, 82, z + 2)), "surface structure");
    require(!accepts(new BoundingBox(x - 2, -26, z - 2, x + 2, -18, z + 2)), "buried structure");
    require(
        accepts(new BoundingBox(x - 1, -125, z - 1, x + 1, -110, z + 1)), "unaffected structure");
    for (Block obstruction : new Block[] {WATER, LAVA, ICE, CHEST, OAK_LOG}) {
      at(0, 78, 0, obstruction);
      require(!accepts(null), "unsafe roof " + obstruction);
    }
    at(0, 78, 0, STONE);
    for (Block fluid : new Block[] {WATER, LAVA}) {
      at(1, -7, 0, fluid);
      require(!accepts(null), "opened adjacent aquifer");
      at(1, -7, 0, STONE);
    }
    at(0, -80, 0, STONE);
    require(!accepts(null), "missed sealed fault");
    at(0, -80, 0, AIR);
    for (int dx = -1; dx <= 1; dx++)
      for (int dz = -1; dz <= 1; dz++) if (dx != 0 || dz != 0) at(dx, -81, dz, STONE);
    require(!accepts(null), "accepted a one-block passage");
    require(chunks[4].getBlockState(new BlockPos(x, 78, z)).is(STONE), "preflight changed terrain");
    System.out.println(
        "PROBE opening guards passed for two structure heights, water, lava, ice, chest, tree,"
            + " aquifer, sealed fault and narrow throat");
  }

  static void run(ServerLevel l) throws ReflectiveOperationException {
    new OpeningGuards(l).check();
  }
}
