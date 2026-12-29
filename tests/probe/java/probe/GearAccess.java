package probe;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Apply attribute modifiers immediately in the synchronous player fixture. */
@Mixin(LivingEntity.class)
public interface GearAccess {
  @Invoker("detectEquipmentUpdates")
  void probe$equipment();
}
