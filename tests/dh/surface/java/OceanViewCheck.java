package testfield;

import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import com.seibel.distanthorizons.core.render.QuadTree.LodRenderSection;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import com.seibel.distanthorizons.common.wrappers.block.BiomeWrapper_neoforge;
import com.seibel.distanthorizons.common.wrappers.block.BlockStateWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.fullData.FullDataPointIdMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import descent.OceanView;
import descenthorizons.OceanColumns;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.lang.reflect.Proxy;
import net.minecraft.server.level.ServerLevel;

/** Real DH spans and proxies for the client view. No display, game saves or GPU required. */
final class OceanViewCheck {
  static void require(boolean good, String message) {
    if (!good) throw new AssertionError(message);
  }

  private static int material(ServerLevel level, ServerLevelWrapper_neoforge world,
      FullDataPointIdMap palette, ResourceKey<Biome> biome, Block block) {
    var holder = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome);
    return palette.addIfNotPresentAndGetId(BiomeWrapper_neoforge.getBiomeWrapper(holder,world),
        BlockStateWrapper_neoforge.fromBlockState(block.defaultBlockState(), world));
  }

  private static long span(int id, int low, int high) {
    try {
      return FullDataPointUtil.encode(id, high-low, low+2032, (byte) 2, (byte) 10);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  private static void controls(ServerLevel level, ServerLevelWrapper_neoforge world,
      IClientLevelWrapper client, long pos) {
    var palette = new FullDataPointIdMap(pos);
    int ocean = material(level,world,palette,Biomes.OCEAN,Blocks.WATER);
    int lake = material(level,world,palette,Biomes.PLAINS,Blocks.WATER);
    int river = material(level,world,palette,Biomes.RIVER,Blocks.WATER);
    int rock = material(level,world,palette,Biomes.OCEAN,Blocks.STONE);
    int air = material(level,world,palette,Biomes.OCEAN,Blocks.AIR);
    int lava = material(level,world,palette,Biomes.OCEAN,Blocks.LAVA);
    long bed = span(rock,-80,-50);
    long water = span(ocean,-50,63);
    var cases = java.util.List.of(
        new LongArrayList(),
        LongArrayList.of(water),
        LongArrayList.of(span(lake,-50,63),bed),
        LongArrayList.of(span(river,-50,63),bed),
        LongArrayList.of(span(rock,-50,83),bed),
        LongArrayList.of(span(rock,63,64),water,bed),
        LongArrayList.of(span(ocean,2,63),span(rock,-80,2)),
        LongArrayList.of(span(ocean,0,63),span(rock,-80,0)),
        LongArrayList.of(span(ocean,10,63),span(air,9,10),span(ocean,-50,9),bed),
        LongArrayList.of(span(ocean,10,63),span(ocean,-50,9),bed),
        LongArrayList.of(span(ocean,-50,62),bed),
        LongArrayList.of(span(lava,-50,63),bed),
        LongArrayList.of(water,span(air,-60,-50)),
        LongArrayList.of(water,span(rock,-60,-51)));
    require(OceanColumns.view(palette,null)==null,"invented missing column");
    try (var mesh = OceanColumns.begin(client)) {
      for (var c : cases) require(OceanColumns.view(palette,c)==c, "unsafe clip " + cases.indexOf(c));
      require(mesh.mode()==0,"unrelated tile scheduled");
      var split=LongArrayList.of(span(air,63,110),span(ocean,7,63),span(ocean,1,7),
          span(ocean,0,1),span(ocean,-50,0),bed);
      var copy=new LongArrayList(split);
      var cut=OceanColumns.view(palette,split);
      require(cut.size()==4 && cut.getLong(1)==split.getLong(1) && cut.getLong(2)==split.getLong(2)
          && FullDataPointUtil.getId(cut.getLong(3))==rock && split.equals(copy), "split at zero");
      OceanView.update(level,true,false,62);
      require(OceanColumns.view(palette,split)!=split,"camera change midway through mesh");
      require(OceanColumns.stale(mesh.mode(),client),"in-flight trim not scheduled");
    }
    OceanView.clear();
    System.out.println("RESULT ocean 14 pass-through controls, split spans and in-flight dive passed");
  }

  static void run(ServerLevel level, ServerLevelWrapper_neoforge world, FullDataSourceV2 data) {
    MeshCheck.run(level, world, data);
    var client = (IClientLevelWrapper) Proxy.newProxyInstance(
        IClientLevelWrapper.class.getClassLoader(), new Class<?>[] {IClientLevelWrapper.class},
        (proxy, method, args) -> switch (method.getName()) {
          case "getWrappedMcObject" -> level;
          case "getMinHeight" -> level.getMinBuildHeight();
          default -> throw new AssertionError(method.getName());
        });
    require(LodRenderSection.class.getDeclaredMethods().length > 0
        && FullDataToRenderDataTransformer.class.getDeclaredMethods().length > 0, "DH classes");
    OceanView.update(level, true, true, 100);
    controls(level, world, client, data.getPos());
    OceanView.update(level, true, true, 100);
    int mode, total = 0, drawn = 0, reduced = 0, zero = -level.getMinBuildHeight();
    int paletteSize = data.mapping.size();
    try (var mesh = OceanColumns.begin(client)) {
      for (int x = 0; x < 16; x++)
        for (int z = 0; z < 16; z++) {
          var col = data.getColumnAtRelPos(x, z);
          var original = new LongArrayList(col);
          var view = OceanColumns.view(data.mapping, col);
          require(original.equals(col), "modified source");
          total += col.size();
          drawn += view.size();
          if (view != col) {
            ++reduced;
            long bed = view.getLong(view.size()-1);
            long water = view.getLong(view.size()-2);
            var mat = data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(bed));
            require(FullDataPointUtil.getBottomY(bed)==zero && FullDataPointUtil.getHeight(bed)==1
                && mat.isSolid() && mat.getOpacity() >= 16
                && FullDataPointUtil.getBottomY(water)==zero+1, "open or displaced floor");
            for (int j = 0; j < view.size()-1; ++j) {
              long a = original.getLong(j), b = view.getLong(j);
              require(FullDataPointUtil.getBottomY(a)+FullDataPointUtil.getHeight(a)
                  == FullDataPointUtil.getBottomY(b)+FullDataPointUtil.getHeight(b)
                  && FullDataPointUtil.getId(a)==FullDataPointUtil.getId(b)
                  && FullDataPointUtil.getSkyLight(a)==FullDataPointUtil.getSkyLight(b)
                  && FullDataPointUtil.getBlockLight(a)==FullDataPointUtil.getBlockLight(b), "surface changed");
            }
          }
        }
      mode = mesh.mode();
    }
    System.out.println("RESULT ocean view " + reduced + "/256 reduced, spans " + total + " -> " + drawn);
    require(reduced>0 && drawn<total && data.mapping.size()==paletteSize, "no reduction or changed palette");
    var first = data.getColumnAtRelPos(0,0);
    require(OceanColumns.view(data.mapping, first)==first,"leaked scope");
    require(!OceanColumns.stale(mode,client),"unnecessary rebuild");
    OceanView.update(level,true,false,65);
    require(OceanColumns.stale(mode,client),"missed dive");
    int full;
    try (var mesh = OceanColumns.begin(client)) {
      for (int x = 0; x < 16; ++x)
        for (int z = 0; z < 16; ++z) {
          var c = data.getColumnAtRelPos(x,z);
          require(OceanColumns.view(data.mapping,c)==c,"dive clipped");
        }
      full=mesh.mode();
    }
    require(!OceanColumns.stale(full,client),"repeated refresh");
    for (int i=0; i<40; ++i) OceanView.update(level,true,true,70);
    require(!OceanColumns.stale(full,client),"wave toggled mesh");
    OceanView.update(level,true,true,70);
    require(OceanColumns.stale(full,client),"missed surface");
    OceanView.update(level,false,true,70);
    require(!OceanColumns.stale(full,client),"disabled setting");
    OceanView.update(level,true,true,-10);
    require(!OceanView.limited(level),"dry cave clipped");
    OceanView.clear();
    System.out.println("RESULT ocean dive, cooldown, scope, settings and surface passed");
  }
}
