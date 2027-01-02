package testmod;
import net.minecraft.server.level.ServerLevel;
import terra.ServerWork;

public class DhServerProbe {
  public static void verify(ServerLevel l) throws Exception {
    var q=Class.forName("com.seibel.distanthorizons.core.generation.queues.WorldGenerationQueue",false, DhServerProbe.class.getClassLoader());
    boolean mixed=java.util.Arrays.stream(q.getDeclaredMethods()).anyMatch(m->m.getName().contains("serverBudget"));
    if(!mixed)throw new AssertionError("DH throttling hook not present");
    var owner=ServerWork.class.getDeclaredField("owner");
    owner.setAccessible(true);
    var b=ServerWork.class.getDeclaredField("budget");
    b.setAccessible(true);
    var budget=b.get(null);
    var sample=budget.getClass().getDeclaredMethod("sample",long.class);
    sample.setAccessible(true);
    if(owner.get(null)!=l)throw new AssertionError("dedicated server activation");
    try {
      for(int i=0;i<80;i++)sample.invoke(budget,12_000_000L);
      var p=new SearchProbe.Observer(l);
      net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
          new net.neoforged.neoforge.event.entity.EntityTeleportEvent.TeleportCommand(p,900,99,500));
      if(ServerWork.limit(l)!=1 || ServerWork.limit(new Object())!=Integer.MAX_VALUE)throw new AssertionError();
      for(int i=0;i<40;i++)sample.invoke(budget,12_000_000L);
      if(ServerWork.limit(l)!=2)throw new AssertionError();
      for(int i=0;i<40;i++)sample.invoke(budget,12_000_000L);
      if(ServerWork.limit(l)!=Integer.MAX_VALUE)throw new AssertionError();
      sample.invoke(budget,80_000_000L);
      if(ServerWork.limit(l)!=1)throw new AssertionError();
    } finally {owner.set(null,null);}
    System.out.println("PROBE DH transformed queue, teleport, world scope and recovery passed");
  }
}
