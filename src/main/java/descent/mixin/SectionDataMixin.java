package descent.mixin;

import descent.DeepSections;
import net.minecraft.util.BitStorage;
import net.minecraft.world.level.chunk.Palette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net.minecraft.world.level.chunk.PalettedContainer$Data")
public interface SectionDataMixin extends DeepSections.View {
  @Accessor("storage")
  BitStorage descent$bits();

  @Accessor("palette")
  Palette<?> descent$palette();
}
