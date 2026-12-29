import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import descenthorizons.SurfaceColumns;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.Arrays;

/** World Y zero is included. DH stores relative heights, even in very deep worlds. */
public final class CheckSurface {
  static long point(int id,int low,int high,int min) throws Exception {
    return FullDataPointUtil.encode(id,high-low,low-min,(byte)7,(byte)12);
  }
  static void check(LongArrayList input, int min, long... expected) {
    long[] saved = input.toLongArray();
    var result = SurfaceColumns.view(input,min);
    if (!Arrays.equals(saved,input.toLongArray()) || !Arrays.equals(result.toLongArray(),expected)
        || SurfaceColumns.view(result,min) != result) throw new AssertionError("cutoff");
  }
  public static void main(String[] args) throws Exception {
    for (int min : new int[]{-2032,-2000}) {
      long air=point(1,63,320,min), water=point(2,12,63,min), rock=point(3,-100,12,min);
      check(LongArrayList.of(air,water,rock),min,air,water,point(3,0,12,min));
      check(LongArrayList.of(air,point(2,min,63,min)),min,air,point(2,0,63,min));
      check(LongArrayList.of(point(4,-2,1,min)),min,point(4,0,1,min));
      check(LongArrayList.of(point(2,0,63,min),point(3,min,0,min)),min,point(2,0,63,min));
      check(LongArrayList.of(point(1,min,0,min)),min);
      check(new LongArrayList(),min);
    }
    System.out.println("Cached DH columns and exact Y zero boundary passed");
  }
}
