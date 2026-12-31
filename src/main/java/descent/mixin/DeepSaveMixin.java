package descent.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.mojang.serialization.*;
import descent.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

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

  @WrapOperation(
      method = "write",
      slice =
          @Slice(
              from = @At(value = "CONSTANT", args = "stringValue=block_states"),
              to = @At(value = "CONSTANT", args = "stringValue=biomes")),
      at =
          @At(
              value = "INVOKE",
              target =
                  "Lcom/mojang/serialization/Codec;encodeStart(Lcom/mojang/serialization/DynamicOps;Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;"),
      require = 0)
  private static DataResult<Tag> descent$blockStates(
      Codec<?> codec,
      DynamicOps<Tag> ops,
      Object value,
      Operation<DataResult<Tag>> original,
      @Share("descentEncoder") LocalRef<SectionEncoder> cache) {
    if (ops == NbtOps.INSTANCE
        && Boolean.TRUE.equals(DeepSections.SAVING.get())
        && value instanceof PalettedContainer<?> states) {
      if (cache.get() == null) cache.set(new SectionEncoder());
      var encoded = cache.get().encode(states);
      if (encoded != null) return DataResult.success(encoded);
    }
    return original.call(codec, ops, value);
  }
}
