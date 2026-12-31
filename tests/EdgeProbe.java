import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import descenthorizons.EdgeRecovery;
import java.util.List;

public final class EdgeProbe {
  static void check(boolean ok) {
    if (!ok) throw new AssertionError("edge recovery");
  }

  public static void main(String[] args) {
    checkBounds();
    var tracker = new EdgeRecovery();
    var focus = new DhBlockPos2D(40,968);
    long now = Long.MAX_VALUE - 3_000_000_000L;
    long delay = 15_000_000_000L;
    int total = 0;
    for (var pair : new int[][]{{-4,2},{-4,-2},{-4,3},{0,-4},{-1,-4},{4,0},{4,1}}) {
      long tile = DhSectionPos.encode((byte)10,pair[0],pair[1]);
      var pending = List.of(tile);
      tracker.observe(pending,focus,256,now);
      tracker.observe(pending,focus,256,now+delay-1);
      check(!tracker.permits(tile,256));
      tracker.observe(pending,focus,256,now+delay);
      check(tracker.permits(tile,256) && !tracker.permits(tile,128));
      tracker.observe(pending,new DhBlockPos2D(-100,0),256,now+delay+1);
      check(!tracker.permits(tile,256));
      tracker.observe(List.of(),focus,256,now+delay+2);
      check(!tracker.permits(tile,256));
      for (int x=pair[0]*64;x<pair[0]*64+64;x++)
        for (int z=pair[1]*64;z<pair[1]*64+64;z++)
          if ((x-2)*(x-2)+(z-60)*(z-60)<=256*256)total++;
    }
    check(total==4009);
    for (long invalid : new long[]{DhSectionPos.encode((byte)10,0,0),
        DhSectionPos.encode((byte)10,4,4),DhSectionPos.encode((byte)11,-2,1),
        DhSectionPos.encode((byte)6,0,0)}) {
      tracker.observe(List.of(invalid),focus,256,now);
      tracker.observe(List.of(invalid),focus,256,now+delay);
      check(!tracker.permits(invalid,256));
    }
    System.out.println("7 delayed tiles covering 4009 positions, age, rollover, focus and scope passed");
  }

  private static void checkBounds() {
    var origin = new DhBlockPos2D(40, 968);
    var saved = new java.util.ArrayList<Long>();
    // The 4.1.11 cache held a 9 by 9 square of 64-chunk tiles around spawn.
    for (int x = -4; x <= 4; x++)
      for (int z = -4; z <= 4; z++) saved.add(DhSectionPos.encode((byte) 10, x, z));
    var work = new java.util.ArrayList<>(saved);
    descenthorizons.PreviewBounds.trim(work, origin, origin, 256);
    int count = 0;
    for (long item : work) {
      int x = DhSectionPos.getMinCornerBlockX(item) >> 4;
      int z = DhSectionPos.getMinCornerBlockZ(item) >> 4;
      for (int a=x; a<x+64; ++a)
        for (int b=z; b<z+64; ++b)
          if ((a-2)*(a-2)+(b-60)*(b-60)<=65536) ++count;
    }
    check(count == 205861 && work.size()<saved.size());
    System.out.println("Spawn replay kept " + work.size() + " of 81 tiles, " + count + " positions");
    var random = new java.util.Random(4112);
    for (int k=0; k<512; ++k) {
      var cam = new DhBlockPos2D(random.nextInt(32000)-16000,random.nextInt(32000)-16000);
      var zoom = new DhBlockPos2D(cam.x + random.nextInt(512),cam.z - random.nextInt(512));
      int radius = (k%4+1)*64;
      var expected = new java.util.ArrayList<Long>();
      work.clear();
      for (int j=0; j<16; ++j) {
        int level = 6 + j%6;
        int span = 1 << (level - 4);
        int x = ((cam.x>>4)+random.nextInt(800)-400) >> (level-4);
        int z = ((cam.z>>4)+random.nextInt(800)-400) >> (level-4);
        long pos = DhSectionPos.encode((byte)level,x,z);
        work.add(pos);
        boolean keep = radius < 128 || level < 9 || level > 10;
        for (var point : new DhBlockPos2D[]{cam,zoom})
          for (int u=x*span; !keep && u<(x+1)*span; ++u)
            for (int v=z*span; !keep && v<(z+1)*span; ++v) {
              int dx = u - (point.x>>4), dz = v - (point.z>>4);
              keep = dx*dx + dz*dz <= (radius+2)*(radius+2);
            }
        if (keep) expected.add(pos);
      }
      descenthorizons.PreviewBounds.trim(work,cam,zoom,radius);
      check(work.equals(expected));
    }
    System.out.println("8192 tile bounds, stable order, native fallback and zoom passed");
  }
}
