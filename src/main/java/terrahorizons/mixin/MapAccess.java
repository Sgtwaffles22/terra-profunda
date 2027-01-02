package terrahorizons.mixin;

import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Heightmap.class)
public interface MapAccess {
  @Invoker("setHeight")
  void terraHorizons$setHeight(int x, int z, int firstFree);
}
