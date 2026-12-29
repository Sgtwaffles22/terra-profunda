package probe;

import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPlayer.class)
public interface ExplorerAccess {
  @Accessor("spawnInvulnerableTime")
  void probe$spawnTime(int ticks);
}
