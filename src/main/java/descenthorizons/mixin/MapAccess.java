package descenthorizons.mixin;

import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Heightmap.class)
public interface MapAccess {
  @Invoker("setHeight")
  void descentHorizons$setHeight(int x, int z, int firstFree);
}
