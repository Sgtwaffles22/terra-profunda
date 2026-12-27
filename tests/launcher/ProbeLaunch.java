package harness;

public class ProbeLaunch extends net.neoforged.fml.loading.targets.NeoForgeServerLaunchHandler {
  public String name() {
    return "descenttest";
  }

  protected void runService(String[] args, ModuleLayer layer) throws Throwable {
    var cls = Class.forName(layer.findModule("descentprobe").orElseThrow(), "testmod.Probe");
    cls.getMethod("main", String[].class).invoke(null, (Object) args);
  }
}
