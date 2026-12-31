package testfield;

import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.DhLitWorldGenRegion_neoforge;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public final class RegionCheck {
  public static void run(ServerLevel level) {
    var pos = new ChunkPos(-3, 5);
    var chunk = new LevelChunk(level, pos);
    List<ChunkAccess> list = new ArrayList<>(List.of(chunk));
    var region = new DhLitWorldGenRegion_neoforge(-3, 5, chunk, level, null, list, ChunkStatus.FEATURES, 1, (x,z) -> null);
    var first = region.getChunk(-3,5);
    if (!(first instanceof ImposterProtoChunk wrapper) || wrapper.getWrapped()!=chunk) throw new AssertionError("source");
    BlockPos p = new BlockPos(-48, -227, 80);
    for (int i=0;i<2048;i++) {
      var b=(i%2==0?Blocks.STONE:Blocks.DEEPSLATE).defaultBlockState();
      chunk.getSection(level.getSectionIndex(p.getY())).setBlockState(0,p.getY()&15,0,b);
      var view=region.getChunk(-3,5,ChunkStatus.EMPTY,true);
      if (view!=first || view.getBlockState(p)!=b) throw new AssertionError("stale or unreused wrapper");
      view.setBlockState(p, Blocks.AIR.defaultBlockState(), false);
      if (chunk.getBlockState(p)!=b) throw new AssertionError("write to live chunk");
    }
    var other = CompletableFuture.supplyAsync(() -> region.getChunk(-3,5)).join();
    if (first==other) throw new AssertionError("cross-thread reuse");
    list.set(0,new LevelChunk(level,pos));
    if (region.getChunk(-3,5)==first) throw new AssertionError("replacement at same coordinates");
    System.out.println("RESULT 2048 repeated reads, live edits, write isolation, worker and chunk replacement passed");
  }
}
