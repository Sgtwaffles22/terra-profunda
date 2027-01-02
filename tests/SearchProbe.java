package testmod;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import com.mojang.authlib.GameProfile;

public class SearchProbe {
  static class Observer extends FakePlayer {
    List<String> responses = new ArrayList<>();
    boolean offline;
    Observer(ServerLevel l) { super(l,new GameProfile(UUID.randomUUID(),"FieldTest")); }
    @Override public void sendSystemMessage(Component msg) { responses.add(msg.getString()); }
    @Override public boolean hasDisconnected() {return offline;}
  }
  public static void verify(ServerLevel level) throws Exception {
    var server=level.getServer();
    var tick=Class.forName("terra.BiomeSearch").getDeclaredMethod("tick",MinecraftServer.class);
    tick.setAccessible(true);
    var player=new Observer(level);
    var source=player.createCommandSourceStack().withLevel(level).withPermission(2)
        .withPosition(new Vec3(-652.5,104,-2135.5));
    var dispatcher=server.getCommands().getDispatcher();
    for(String cmd:new String[]{"locate biome terra:high_peaks","terra locate biome terra:high_peaks",
        "terra locate biome #minecraft:is_overworld"}) {
      player.responses.clear();
      long t=System.nanoTime();
      int rc=dispatcher.execute(cmd,source);
      long submitted=System.nanoTime();
      if(rc!=1 || player.responses.size()!=1) throw new AssertionError("submission "+rc+" "+player.responses);
      if(dispatcher.execute(cmd,source)!=0)throw new AssertionError("duplicate");
      int prior=player.responses.size();
      int steps=0;
      long max=0;
      while(player.responses.size()==prior && ++steps<2400) {
        long now=System.nanoTime();
        tick.invoke(null,server);
        max=Math.max(max,System.nanoTime()-now);
        Thread.sleep(5);
      }
      String result=player.responses.getLast();
      System.out.printf("PROBE %s submitMs=%.3f pollMaxMs=%.3f totalMs=%.3f polls=%d %s%n",
          cmd,(submitted-t)*1e-6,max*1e-6,(System.nanoTime()-t)*1e-6,steps,result);
      if(steps>=2400 || cmd.endsWith("high_peaks") && !result.contains("595, 360, 488"))
        throw new AssertionError(player.responses);
    }
    var callback=source.withCallback((ok,value)->{});
    if(dispatcher.execute("terra locate biome #minecraft:is_overworld",callback)!=
       dispatcher.execute("locate biome #minecraft:is_overworld",server.createCommandSourceStack()
          .withLevel(level).withPosition(source.getPosition())))throw new AssertionError("callback");
    dispatcher.execute("terra locate biome terra:high_peaks",source);
    player.offline=true;
    tick.invoke(null,server);
    player.offline=false;
    if(dispatcher.execute("terra locate biome terra:high_peaks",source)!=1)throw new AssertionError("cancel");
    player.offline=true;
    tick.invoke(null,server);
    TerraCommandProbe.verify(level);
  }
}
