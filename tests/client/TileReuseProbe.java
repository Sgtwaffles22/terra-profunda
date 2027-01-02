import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import terrahorizons.SurfaceSamples;
import net.minecraft.world.level.biome.Climate;

public final class TileReuseProbe {
  public static void main(String[] args) {
    net.minecraft.SharedConstants.tryDetectVersion();
    net.minecraft.server.Bootstrap.bootStrap();
    var sampler = Climate.empty();
    var a = Climate.target(1, 0, 0, 0, 0, 0);
    var b = Climate.target(0, 1, 0, 0, 0, 0);
    Operation<Climate.TargetPoint> first = values -> a;
    Operation<Climate.TargetPoint> second = values -> b;
    for (int k = 0; k < 100; k++) {
      try (var parent = new SurfaceSamples()) {
        if (SurfaceSamples.sample(sampler, -1, 65, 4, first) != a) throw new AssertionError("old tile");
        try (var nested = new SurfaceSamples()) {
          if (SurfaceSamples.sample(sampler, -1, 65, 4, second) != b) throw new AssertionError("nested");
        }
        if (SurfaceSamples.sample(sampler, -1, 65, 4, second) != a) throw new AssertionError("parent");
        if (SurfaceSamples.sample(sampler, 255, 65, 4, second) != b) throw new AssertionError("collision");
      }
      try (var clean = new SurfaceSamples()) {
        if (SurfaceSamples.sample(sampler, 255, 65, 4, first) != a) throw new AssertionError("reuse");
      }
    }
    System.out.println("DH rough tiles cleared, nested scopes and collisions passed");
  }
}
