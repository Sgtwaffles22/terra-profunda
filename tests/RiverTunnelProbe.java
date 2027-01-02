package testmod;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.*;
import terra.*;

/** Check actual river blocks in a fresh Ascension world on either ocean setting. */
public final class RiverTunnelProbe {
  private record Point(int x, int z) {
    Point add(int a, int b) { return new Point(x+a, z+b); }
  }
  private static final int[][] DIRS = {{1,0},{0,1},{-1,0},{0,-1}};

  public static void verify(ServerLevel level) {
    var src = level.getChunkSource();
    var gen = (NoiseBasedChunkGenerator) src.getGenerator();
    var strata = (Strata) gen.getBiomeSource();
    var state = src.randomState();
    var model = strata.mountains;
    if (level.getSeed() != -5502766999847365717L || model.generation != 15)
      throw new AssertionError("Wrong river world");
    Point center = strata.size() == 0 ? new Point(432,640) : new Point(-1008,672);
    var profiles = new HashMap<Point,Ascension.Profile>();
    var visit = new ArrayDeque<Point>();
    visit.add(center);
    while (!visit.isEmpty()) {
      Point point = visit.remove();
      if (profiles.containsKey(point)) continue;
      var p = model.terrainProfile(gen,state,point.x,point.z);
      if (!p.riverTunnel()) continue;
      profiles.put(point,p);
      for (var dir : DIRS) visit.add(point.add(dir[0],dir[1]));
    }
    if (profiles.size() < 150 || profiles.size() > 5000)
      throw new AssertionError("Unexpected size " + profiles.size());
    System.out.println("PROBE roof "+profiles.size()+" at "+center);
    var chunks = new HashMap<Long,ChunkAccess>();
    var pos = new BlockPos.MutableBlockPos();
    int queries=0, min=255, max=0;
    var path = new HashSet<Point>();
    for (var e : profiles.entrySet()) {
      Point point=e.getKey(); int x=point.x, z=point.z;
      var p=e.getValue();
      var chunk=chunks.computeIfAbsent(net.minecraft.world.level.ChunkPos.asLong(x>>4,z>>4),
          k -> level.getChunk(x>>4,z>>4,ChunkStatus.CARVERS,true));
      if (!chunk.getBlockState(pos.set(x,62,z)).getFluidState().is(FluidTags.WATER))
        throw new AssertionError("Water interrupted "+point);
      min=Math.min(min,p.archRoof()-63);
      max=Math.max(max,p.archRoof()-63);
      if (p.archRoof()<68 || p.bed()-p.archRoof()<5) throw new AssertionError("Roof depth "+point);
      for(int y=63;y<=p.bed();y++) {
        var block=chunk.getBlockState(pos.set(x,y,z));
        if (y<p.archRoof() ? !block.isAir() : !block.blocksMotion())
          throw new AssertionError("Obstruction or gap "+pos+" "+block+" "+p);
      }
      if (((x | z)&3)==0) {
        var col=gen.getBaseColumn(x,z,level,state);
        if(!col.getBlock(62).getFluidState().is(FluidTags.WATER)
            || !col.getBlock(p.archRoof()-1).isAir() || !col.getBlock(p.archRoof()).blocksMotion()
            || !col.getBlock(p.bed()).blocksMotion() || !col.getBlock(p.bed()+1).isAir())
          throw new AssertionError("Column "+point);
        for (var type : new Heightmap.Types[]{Heightmap.Types.WORLD_SURFACE_WG,Heightmap.Types.OCEAN_FLOOR_WG})
          if (gen.getBaseHeight(x,z,type,level,state)!=p.bed()+1)
            throw new AssertionError("Height "+point);
        for (int d=0;d<=2;d++) try (var grid=new PreviewGrid(gen,state,d)) {
          if (PreviewGrid.surface(gen,state,level,model,x,z)!=p.bed()+1)
            throw new AssertionError("DH "+point);
        }
        queries++;
      }
    }
    // Use completed chunks, including decoration. Only count navigable 3x3 spaces.
    var water=new HashSet<Point>();
    var sky=new HashSet<Point>();
    for (Point point:profiles.keySet())
      for (int dx=-7;dx<=7;dx++) for(int dz=-7;dz<=7;dz++) {
        Point pt=point.add(dx,dz);
        if (!water.add(pt)) continue;
        int x=pt.x,z=pt.z;
        if (!level.getBlockState(pos.set(x,62,z)).getFluidState().is(FluidTags.WATER)
            || !level.getBlockState(pos.set(x,63,z)).isAir()
            || !level.getBlockState(pos.set(x,64,z)).isAir()
            || !level.getBlockState(pos.set(x,65,z)).isAir()) water.remove(pt);
        else if (level.canSeeSky(pos.set(x,63,z))) sky.add(pt);
      }
    outer: for (Point point:water) {
      for (int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++)
        if (!water.contains(point.add(dx,dz))) continue outer;
      path.add(point);
    }
    Point begin=profiles.keySet().stream().filter(path::contains).findFirst().orElseThrow();
    visit.add(begin);
    var mouths=new HashSet<Point>();
    while (!visit.isEmpty()) {
      var p=visit.remove();
      if (!path.remove(p)) continue;
      if (sky.contains(p)) mouths.add(p);
      for (var dir:DIRS) visit.add(p.add(dir[0],dir[1]));
    }
    int distance=0;
    Point a=null,b=null;
    for (var p:mouths) for (var q:mouths) {
      int span=Math.max(Math.abs(p.x-q.x),Math.abs(p.z-q.z));
      if(span>distance){distance=span;a=p;b=q;}
    }
    System.out.println("PROBE river chunks="+chunks.size()+" min="+min+" max="+max+" checks="+queries
        +" daylight="+mouths.size()+" open="+a+" to "+b+" span="+distance);
    if(distance<32 || queries==0 || chunks.size()<2) throw new AssertionError("No through route");
  }
}
