package visual;

import com.seibel.distanthorizons.common.wrappers.world.ClientLevelWrapper_neoforge;
import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import descenthorizons.*;
import descent.OceanView;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.client.multiplayer.ClientLevel;
import java.util.*;
import com.seibel.distanthorizons.common.wrappers.block.BlockStateWrapper_neoforge;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.world.level.block.Blocks;

public class ColumnCheck {
  private static long sample(Object[] states, int[] ids, ObjectOpenHashSet<?>[] filters, boolean cached) {
    long checksum = 0;
    for (int i = 0; i < 64; i++) {
      var lookup = cached ? OceanColumns.filters() : null;
      for (int j = 0; j < states.length; ++j) {
        Object state = states[j];
        for (int k = 0; k < filters.length; k++) {
          boolean match = lookup != null ? lookup.contains(k, filters[k], state, ids[j])
              : filters[k].contains(state);
          checksum = checksum * 31 + (match ? 1 : 0);
        }
      }
    }
    return checksum;
  }

  private static void checkFilters(com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper wrapper) {
    var filters = new ObjectOpenHashSet<?>[] {
      BlockStateWrapper_neoforge.getRendererIgnoredBlocks(wrapper),
      BlockStateWrapper_neoforge.getRendererIgnoredCaveBlocks(wrapper),
      BlockStateWrapper_neoforge.getWaterSurfaceReplacementBlocks(wrapper)
    };
    var blocks = List.of(Blocks.AIR, Blocks.WATER, Blocks.DEEPSLATE, Blocks.STONE,
        Blocks.SAND, Blocks.KELP, Blocks.LAVA, Blocks.GLOWSTONE, Blocks.ICE, Blocks.AMETHYST_BLOCK,
        Blocks.DIRT, Blocks.DIAMOND_ORE, Blocks.CAVE_AIR, Blocks.BASALT, Blocks.SEAGRASS);
    var states = new Object[4096];
    var ids = new int[states.length];
    var rng = new Random(418);
    for (int i = 0; i < states.length; ++i) {
      ids[i] = rng.nextInt(i % 4 == 0 ? blocks.size() : 4);
      var block = blocks.get(ids[i]);
      states[i] = BlockStateWrapper_neoforge.fromBlockState(block.defaultBlockState(), wrapper);
    }
    long[][] nanos = new long[2][7];
    long nativeResult = sample(states, ids, filters, false);
    for (int i = -3; i < 7; i++) {
      for (int k = 0; k < 2; k++) {
        int version = (i+k)&1;
        long t = System.nanoTime();
        try (var mesh = OceanColumns.begin(wrapper)) {
          if (sample(states, ids, filters, version == 1) != nativeResult) throw new AssertionError("filters");
        }
        if (i >= 0) nanos[version][i] = System.nanoTime() - t;
        if (OceanColumns.filters() != null) throw new AssertionError("mesh leak");
      }
    }
    for (long[] r : nanos) Arrays.sort(r);
    System.out.println("FOGTEST 786432 filter decisions, median ms native "
        + nanos[0][3]/1e6 + " cached " + nanos[1][3]/1e6);
    try (var mesh = OceanColumns.begin(wrapper)) {
      var cache = OceanColumns.filters();
      var a = new ObjectOpenHashSet<Object>();
      var b = new ObjectOpenHashSet<Object>();
      a.add(states[0]);
      b.add(new Object());
      if (!cache.contains(0,a,states[0], 0) || cache.contains(0,b,states[0], 0))
        throw new AssertionError("stale rule");
      try (var nested = OceanColumns.begin(wrapper)) {
        if (OceanColumns.filters() == cache) throw new AssertionError("nested");
      }
      if (OceanColumns.filters() != cache) throw new AssertionError("restore");
      for (int i = 0; i < 4096; ++i) {
        Object state = new Object();
        if (cache.contains(i%3, a, state, i*256) || !cache.contains(i%3,a,states[0], 0))
          throw new AssertionError("collision");
      }
    }
  }

  public static void run(ClientLevel level) {
    var wrapper=ClientLevelWrapper_neoforge.getWrapper(level);
    checkFilters(wrapper);
    var random=new Random(417);
    OceanView.clear();
    int[] nativeCalls={0};
    try (var list=new RenderDataPointReducingList(); var in=ColumnRenderView.getPooled();
         var out=ColumnRenderView.getPooled()) {
      var input=LongArrayList.wrap(new long[128]);
      var dst=LongArrayList.wrap(new long[16]);
      var empty=LongArrayList.wrap(new long[1]);
      in.populate(input,empty,128,0,0,128);
      out.populate(dst,empty,16,0,0,16);
      for (int i=0;i<128;i++) {
        int bottom=(127-i)*12;
        input.set(i,RenderDataPointUtil.createDataPoint(bottom+10,bottom,
            ((i%3==0?120:255)<<24)|random.nextInt(1<<24),i%16,6,i%8));
      }
      for (int i=0; i<4; ++i) {
        OceanView.update(level,true,i==0,i==0?120:-800);
        if(OceanView.limited(level)!=(i==0))throw new AssertionError("camera");
        if(i==1)input.set(20,input.getLong(20)^(1L<<32));
        if(i==2)input.set(20,input.getLong(20)^(1L<<36));
        int material=i==3?4:1;
        java.util.function.LongPredicate model=v->RenderDataPointUtil.getBlockMaterialId(v)<material;
        out.changeVerticalSizeFrom(in,list,model);
        long[] expected=dst.toLongArray();
        try(var mesh=OceanColumns.begin(wrapper)) {
          if (mesh==null)throw new AssertionError("mesh scope");
          for(int j=0;j<2;j++) {
            Arrays.fill(dst.elements(),-1);
            out.changeVerticalSizeFrom(in,list,v->{
              if(!ColumnReuse.worker().accepts(in,out))nativeCalls[0]++;
              return model.test(v);
            });
            if(!Arrays.equals(dst.elements(),expected))throw new AssertionError("diving mismatch");
          }
        }
        if (nativeCalls[0] != (i+1)*128)throw new AssertionError("miss/hit count "+nativeCalls[0]);
      }
      System.out.println("FOGTEST above, submerged, changed light, changed material and warm vertical cache passed");
    } finally {OceanView.clear();}
  }
}
