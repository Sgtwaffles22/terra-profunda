package descent;

import java.lang.reflect.Field;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * DH has no public height callback. Resolve the 3.5 parameter layout once, and keep the original
 * estimate for all other generators and unknown DH layouts.
 */
public final class HorizonSurface {
  private HorizonSurface() {}

  public static volatile boolean enabled = true;

  private record Fields(Field source, Field level, Field random) {}

  private static final ClassValue<Fields> VERSION =
      new ClassValue<>() {
        protected Fields computeValue(Class<?> type) {
          try {
            var f =
                new Fields(
                    type.getField("biomeSource"),
                    type.getField("serverLevel"),
                    type.getField("randomState"));
            if (f.source.trySetAccessible()
                && f.level.trySetAccessible()
                && f.random.trySetAccessible()) return f;
          } catch (ReflectiveOperationException | RuntimeException unsupported) {
          }
          return null;
        }
      };

  public static int adjust(Object params, int x, int z, int height) {
    if (!enabled || params == null || height < -64 || height > 302) return height;
    var f = VERSION.get(params.getClass());
    if (f != null)
      try {
        if (f.source.get(params) instanceof Strata s
            && s.geo.enabled
            && f.level.get(params) instanceof ServerLevel world
            && f.random.get(params) instanceof RandomState random)
          return Relief.distant(s, random.sampler(), world.getSeed(), x, z, height);
      } catch (IllegalAccessException | RuntimeException error) {
        enabled = false;
        com.mojang.logging.LogUtils.getLogger().warn("DH rough surface hook unavailable", error);
      }
    return height;
  }
}
