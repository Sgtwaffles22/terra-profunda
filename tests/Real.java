package testmod;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;

@Mod("terraprobe")
public class Real {
  int ticks;
  SearchProbe.Observer player;
  long started, prior, worst;
  public Real() {
    NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e)->{
      if(++ticks<110)return;
      var server=e.getServer();
      try {
        ServerLevel l=server.overworld();
        if (ticks==110) {
          if(!(l.getChunkSource().getGenerator().getBiomeSource() instanceof terra.Strata))throw new AssertionError();
          DhServerProbe.verify(l);
          player=new SearchProbe.Observer(l);
          return;
        }
        if(ticks<120)return;
        if(ticks==120) {
          var source=player.createCommandSourceStack().withLevel(l).withPermission(2)
              .withPosition(new Vec3(-652.5,104,-2135.5));
          started=prior=System.nanoTime();
          server.getCommands().performPrefixedCommand(source,"terra locate biome terra:high_peaks");
          System.out.printf("PROBE command returned in %.3f ms %s%n",(System.nanoTime()-started)*1e-6,player.responses);
          if(player.responses.size()!=1||!player.responses.getFirst().contains("Searching")) throw new AssertionError("unexpected response");
          return;
        }
        long now=System.nanoTime();
        worst=Math.max(worst,now-prior);
        prior=now;
        if(player.responses.size()<2&&ticks<520)return;
        System.out.printf("PROBE response after %d ticks, %.2f ms elapsed, longest tick interval %.2f ms, %s%n",
            ticks-120,(now-started)*1e-6,worst*1e-6,player.responses);
        if(!player.responses.getLast().contains("595, 360, 488"))throw new AssertionError("unexpected result");
        System.out.println("PROBE PASSED");
      } catch(Throwable t) {t.printStackTrace();}
      server.halt(false);
    });
  }
}
