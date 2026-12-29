package descent.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import descent.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkSerializer.class)
abstract class DeepSaveMixin {
  @WrapMethod(method = "write")
  private static CompoundTag descent$encode(
      ServerLevel level, ChunkAccess chunk, Operation<CompoundTag> original) {
    Boolean previous = DeepSections.SAVING.get();
    DeepSections.SAVING.set(DeepSections.ENABLED && Depth.matches(level));
    try {
      return original.call(level, chunk);
    } finally {
      if (previous == null) DeepSections.SAVING.remove();
      else DeepSections.SAVING.set(previous);
    }
  }
}
