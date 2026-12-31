import com.seibel.distanthorizons.core.dataObjects.render.columnViews.ColumnRenderView;
import com.seibel.distanthorizons.core.util.RenderDataPointReducingList;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import descenthorizons.VerticalMerge;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Arrays;
import java.util.Random;
import java.util.function.LongPredicate;

/** Run on the classpath with the unmodified DH 3.5.0 JAR, NeoForge libraries and mod JAR. */
public final class VerticalMergeProbe {
  private static MethodHandle step(String name, Class<?> type, Class<?>... parameters) {
    try {
      var list = RenderDataPointReducingList.class;
      return MethodHandles.privateLookupIn(list, MethodHandles.lookup())
          .findVirtual(list, name, MethodType.methodType(type, parameters));
    } catch (ReflectiveOperationException e) {
      throw new AssertionError(e);
    }
  }

  private static final MethodHandle SMALL =
      step("mergeVerySmallConnectedSegments", boolean.class, int.class);
  private static final MethodHandle CONNECTED =
      step("mergeConnectedSegments", boolean.class, int.class);
  private static final MethodHandle ONE =
      step("tryMergeStep1", int.class, int.class, boolean.class);
  private static final MethodHandle LEAST =
      step("removeLeastImportantSegments", boolean.class, int.class);
  private static final MethodHandle MODELS = step("dropModelSegments", boolean.class, int.class);
  private static final MethodHandle BOTTOM = step("forceBottomToMerge", void.class, int.class);

  private static int tryMerge(RenderDataPointReducingList list, int index) {
    try {
      return (int) ONE.invokeExact(list, index, false);
    } catch (Throwable e) {
      throw new AssertionError(e);
    }
  }

  private static void optimized(RenderDataPointReducingList list, int limit) throws Throwable {
    if ((boolean) SMALL.invokeExact(list, limit)) return;
    if (list.getSizeWithAir() < 16
        ? (boolean) CONNECTED.invokeExact(list, limit)
        : VerticalMerge.run(list, limit, node -> tryMerge(list, node))) return;
    if ((boolean) LEAST.invokeExact(list, limit)) return;
    if ((boolean) MODELS.invokeExact(list, limit)) return;
    BOTTOM.invokeExact(list, limit);
  }

  private record Column(long[] data, int limit, LongPredicate isModel) {
    static Column create(Random r, int count, int mode) {
      int position = 0;
      long[] data = new long[count];
      for (int i = count - 1; i >= 0; i--) {
        if (mode != 0 && r.nextInt(4) == 0) position += 1 + r.nextInt(7);
        int top = position + 1 + r.nextInt(mode == 2 ? 3 : 8);
        int alpha =
            switch (mode) {
              case 0, 1 -> 255;
              case 2 -> (i & 1) == 0 ? 255 : 120;
              default -> r.nextInt(5) == 0 ? 128 : 255;
            };
        int color = (alpha << 24) | r.nextInt(1 << 24);
        data[i] =
            RenderDataPointUtil.createDataPoint(
                top, position, color, r.nextInt(16), r.nextInt(16), r.nextInt(8));
        position = top;
      }
      int models = mode == 4 ? r.nextInt(9) : mode == 3 ? 1 : 0;
      return new Column(
          data,
          2 + r.nextInt(Math.min(count - 2, 62)),
          v -> RenderDataPointUtil.getBlockMaterialId(v) < models);
    }
  }

  // Mirror the sort hook while using DH's actual populate, link, merge and copy methods.
  private static final class OrderedList extends RenderDataPointReducingList {
    private final boolean sizes;
    OrderedList(){this(true);}
    OrderedList(boolean sizes){this.sizes = sizes;}
    @Override
    public void sortBySize(int count) {
      if (!sizes || !descenthorizons.SizeOrder.sort(this, count)) super.sortBySize(count);
    }
    @Override
    public void sortByPosition(int count) {
      if (!VerticalMerge.sortIfOrdered(this, count)) super.sortByPosition(count);
    }
  }

  // Previous uses 4.1.6's ordered positions and identical merge hook. Include the actual
  // lookup, classification, storage and copy cost on the new path, including cold misses.
  private static long bench(Column[] data, boolean current) throws Throwable {
    long value = 0;
    var cache = new descenthorizons.ColumnReuse();
    try(var list = new OrderedList(current); var in=ColumnRenderView.getPooled();
        var out=ColumnRenderView.getPooled()){
      var empty = new LongArrayList();
      var dst = LongArrayList.wrap(new long[64]);
      for(var c:data){
        in.populate(LongArrayList.wrap(c.data),empty,c.data.length,0,0,c.data.length);
        out.populate(dst,empty,c.limit,0,0,c.limit);
        boolean eligible=current && cache.accepts(in,out);
        if(!eligible || !cache.reuse(in,out,c.isModel)){
          try{
            list.populate(in,eligible?cache:c.isModel);
            optimized(list,c.limit);
            list.copyTo(out);
            if(eligible)cache.finish(in,out);
          }finally{if(eligible)cache.clear();}
        }
        for(int i=0;i<c.limit;i++)value=value*31+out.get(i);
      }
    }
    return value;
  }

  private static void compareVersions() throws Throwable {
    var random=new Random(417);
    var data=new Column[4096];
    for(boolean repeat:new boolean[]{false,true}){
      for(int i=0;i<data.length;i++)
        data[i]=repeat && i%4!=0?data[i-1]:Column.create(random,128+random.nextInt(128),3);
      long value=bench(data,false);
      if(bench(data,true)!=value)throw new AssertionError();
      double[][] times=new double[2][7];
      for(int i=0;i<7;i++)for(int k=0;k<2;k++){
        int version=(i+k)&1;
        long start=System.nanoTime();
        if(bench(data,version==1)!=value)throw new AssertionError();
        times[version][i]=(System.nanoTime()-start)/1.e6;
      }
      for(var t:times)Arrays.sort(t);
      System.out.printf("4096 tall columns, repeat=%s, median ms 416 %.2f 417 %.2f%n",
          repeat,times[0][3],times[1][3]);
    }
  }

  private static void checkOrdering() throws Throwable {
    var random = new Random(352407L);
    Column[] cases = new Column[4096];
    for (int i = 0; i < cases.length; i++) {
      Column column = Column.create(random, 4 + random.nextInt(240), i % 5);
      if ((i & 1) == 0) LongArrays.reverse(column.data);
      else LongArrays.shuffle(column.data, random);
      cases[i] = column;
    }
    long[][] expected = new long[cases.length][];
    pass(cases, false, expected);
    pass(cases, true, expected);

    try (var list = new RenderDataPointReducingList(); var input = ColumnRenderView.getPooled()) {
      long[] data = cases[0].data;
      input.populate(LongArrayList.wrap(data), new LongArrayList(), data.length, 0, 0, data.length);
      list.populate(input, v -> false);
      int[] order = {3, 2, 1, 0};
      for (int i = 0; i < order.length; i++) list.setSortingIndex(i, order[i]);
      if (!VerticalMerge.sortIfOrdered(list, order.length)) throw new AssertionError("Missed reverse");
      for (int i = 0; i < order.length; i++) {
        if (list.getSortingIndex(i) != i) throw new AssertionError("Wrong index order");
      }
      if (!VerticalMerge.sortIfOrdered(list, order.length)) throw new AssertionError("Missed sorted");

      for (int i = 0; i < order.length; i++) list.setSortingIndex(i, order[i]);
      // A late tie must fall back without reordering the input, even its ordered prefix.
      list.setData(0, list.getData(1));
      if (VerticalMerge.sortIfOrdered(list, order.length)) throw new AssertionError("Accepted tie");
      for (int i = 0; i < order.length; i++) {
        if (list.getSortingIndex(i) != order[i]) throw new AssertionError("Modified fallback");
      }
    }
    System.out.println("Identical ascending and shuffled columns: " + cases.length);
  }

  private static void checkReuse() throws Throwable {
    var rnd = new Random(417);
    try (var list = new OrderedList(); var vanilla = new RenderDataPointReducingList();
        var input = ColumnRenderView.getPooled(); var out = ColumnRenderView.getPooled();
        var reference = ColumnRenderView.getPooled()) {
      var cache = descenthorizons.ColumnReuse.worker();
      var empty = new LongArrayList();
      var dst = LongArrayList.wrap(new long[80]);
      var expected = LongArrayList.wrap(new long[80]);
      int hits=0;
      for(int i=0; i<1200; ++i) {
        var c=Column.create(rnd, 64+rnd.nextInt(193),i%5);
        var data=new long[c.data.length+10];
        System.arraycopy(c.data,0,data,3,c.data.length);
        input.populate(LongArrayList.wrap(data),empty,c.data.length,3,0,c.data.length);
        for (int j=0;j<8;j++) {
          int limit=j<6?c.limit:Math.max(2,c.limit-1);
          if(j==2)data[8] ^= 1L<<32;
          if(j==4)data[9]=0;
          LongPredicate test = j<4?c.isModel:v->true;
          out.populate(dst,empty,limit,7,0,limit);
          reference.populate(expected,empty,limit,7,0,limit);
          vanilla.populate(input,test);
          vanilla.reduce(limit);
          vanilla.copyTo(reference);
          Arrays.fill(dst.elements(),-1L);
          if(!cache.accepts(input,out))throw new AssertionError();
          if(!cache.reuse(input,out,test)){
            try{
              list.populate(input,cache);
              optimized(list,limit);
              list.copyTo(out);
              cache.finish(input,out);
            }finally{cache.clear();}
          }else ++hits;
          if(dst.getLong(6)!=-1 || dst.getLong(limit+7)!=-1 ||
              !Arrays.equals(dst.elements(),7,7+limit,expected.elements(),7,7+limit))
            throw new AssertionError("replay "+i+" "+j);
        }
      }
      if(hits<4800)throw new AssertionError("reuse "+hits);
      System.out.println("DH vertical cache identical across 9600 calls, hits "+hits);
    }
  }

  // Reuse geometry while changing light and color, then force a cache-key
  // collision by moving an interior boundary. Compare all packed outputs.
  private static void checkLayouts() throws Throwable {
    var random = new Random(4112);
    var cases = new Column[2048];
    for (int i = 0; i < cases.length; ++i) {
      int n = 48 + (i / 8) % 160;
      long[] data = new long[n];
      for (int j = 0; j < n; ++j) {
        int y = j * 8;
        int low = y + (j == 10 && (i & 2) != 0 ? 1 : 0);
        int high = y + 8 + (j == 9 && (i & 2) != 0 ? 1 : 0);
        int alpha = j % 3 == 0 ? 0x90000000 : 0xff000000;
        data[n - 1 - j] = RenderDataPointUtil.createDataPoint(
            high, low, alpha | random.nextInt(1 << 24),
            random.nextInt(16), random.nextInt(16), random.nextInt(8));
      }
      cases[i] = new Column(data, 16, v -> RenderDataPointUtil.getBlockMaterialId(v) == 3);
    }
    var reference = new long[cases.length][];
    pass(cases, false, reference);
    pass(cases, true, reference);
    System.out.println("2048 layouts with ties, changed spans, light, color and material passed");
  }

  private static long pass(Column[] cases, boolean fast, long[][] expected) throws Throwable {
    long sum = 0;
    try (var list = fast ? new OrderedList() : new RenderDataPointReducingList();
        var input = ColumnRenderView.getPooled();
        var output = ColumnRenderView.getPooled()) {
      var empty = new LongArrayList();
      var buffer = LongArrayList.wrap(new long[64]);
      for (int i = 0; i < cases.length; i++) {
        var c = cases[i];
        input.populate(LongArrayList.wrap(c.data), empty, c.data.length, 0, 0, c.data.length);
        output.populate(buffer, empty, c.limit, 0, 0, c.limit);
        list.populate(input, c.isModel);
        if (fast) optimized(list, c.limit);
        else list.reduce(c.limit);
        list.copyTo(output);
        for (int j = 0; j < c.limit; j++) sum = sum * 31 + output.get(j);
        if (expected != null) {
          if (!fast) expected[i] = Arrays.copyOf(buffer.elements(), c.limit);
          else if (!Arrays.equals(expected[i], 0, c.limit, buffer.elements(), 0, c.limit))
            throw new AssertionError("Output disagreement at column " + i);
        }
      }
    }
    return sum;
  }

  private static double timed(Column[] cases, boolean fast, long expected) throws Throwable {
    long start = System.nanoTime();
    long sum = pass(cases, fast, null);
    if (sum != expected) throw new AssertionError("Timed output mismatch");
    return (System.nanoTime() - start) * 1e-6;
  }

  public static void main(String[] args) throws Throwable {
    compareVersions();
    checkOrdering();
    checkLayouts();
    checkReuse();
    var r = new Random(45281092);
    Column[] cases = new Column[8192];
    for (int i = 0; i < cases.length; i++) cases[i] = Column.create(r, 4 + r.nextInt(240), i % 5);
    long[][] expected = new long[cases.length][];
    pass(cases, false, expected);
    pass(cases, true, expected);
    System.out.println("Identical packed columns: " + cases.length);

    // Dense strata with gaps and mixed opacity, representing a tall column with caves.
    for (int i = 0; i < cases.length; i++) cases[i] = Column.create(r, 128 + r.nextInt(128), 3);
    long checksum = pass(cases, false, expected);
    pass(cases, true, expected);
    double[] baseline = new double[5], optimized = new double[5];
    for (int i = 0; i < baseline.length; i++) {
      if ((i & 1) == 0) {
        baseline[i] = timed(cases, false, checksum);
        optimized[i] = timed(cases, true, checksum);
      } else {
        optimized[i] = timed(cases, true, checksum);
        baseline[i] = timed(cases, false, checksum);
      }
    }
    Arrays.sort(baseline);
    Arrays.sort(optimized);
    System.out.printf(
        "Identical tall columns: %d. Median ms, native %.1f optimized %.1f%n",
        cases.length, baseline[2], optimized[2]);
  }
}
