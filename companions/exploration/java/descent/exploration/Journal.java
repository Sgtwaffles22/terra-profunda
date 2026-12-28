package descent.exploration;

import descent.*;
import descent.api.Links;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class Journal {
  private static Supplier<AttachmentType<CompoundTag>> DATA;
  private static final Map<Player, Long> LAST = new WeakHashMap<>();

  static void register(DeferredRegister<AttachmentType<?>> types) {
    DATA =
        types.register(
            "journal",
            () ->
                AttachmentType.builder(() -> new CompoundTag())
                    .serialize(CompoundTag.CODEC)
                    .copyOnDeath()
                    .sync((holder, to) -> holder == to, ByteBufCodecs.COMPOUND_TAG)
                    .build());
    NeoForge.EVENT_BUS.addListener(Journal::kill);
  }

  static void sync(ServerPlayer p) {
    p.syncData(DATA.get());
  }

  public static CompoundTag read(Player p) {
    return p.getData(DATA);
  }

  public static void note(ServerPlayer p, String key) {
    var t = read(p);
    if (!t.getBoolean(key)) {
      t.putBoolean(key, true);
      p.syncData(DATA.get());
    }
  }

  private static void kill(LivingDeathEvent e) {
    if (e.getSource().getEntity() instanceof ServerPlayer p) {
      var id =
          net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(
              e.getEntity().getType());
      if (id.getNamespace().equals("descent")
          && java.util.Set.of("lost_foreman", "iron_sovereign", "iron_colossus", "cinder_king")
              .contains(id.getPath())) note(p, id.getPath());
    }
  }

  static void track(ServerPlayer p) {
    if ((p.tickCount + p.getId()) % 20 != 0
        || p.isFakePlayer()
        || p.isSpectator()
        || !Gates.active(p.serverLevel())) return;
    var pos = p.blockPosition();
    if (pos.getY() >= -64 || !p.serverLevel().hasChunkAt(pos)) return;
    long cell = BlockPos.asLong(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
    if (Objects.equals(LAST.get(p), cell)) return;
    LAST.put(p, cell);
    var l = p.serverLevel();
    var tag = read(p);
    boolean changed = false;
    if (pos.getY() < tag.getInt("Low")) {
      tag.putInt("Low", pos.getY());
      changed = true;
    }
    var biome = l.getBiome(pos).unwrapKey().orElseThrow().location();
    if (!tag.getBoolean("biome." + biome) && tag.getInt("Count") < 128) {
      tag.putBoolean("biome." + biome, true);
      tag.putInt("Count", tag.getInt("Count") + 1);
      changed = true;
    }
    var center = Links.settlement(l, pos);
    if (center != null) {
      String key = "town." + center.asLong();
      if (!tag.contains(key) && tag.getInt("Visits") < 64) {
        var start =
            l.structureManager()
                .getStructureWithPieceAt(
                    pos,
                    h -> h.value() instanceof descent.api.Landmark site && site.district() >= 0);
        tag.putInt(key, ((descent.api.Landmark) start.getStructure()).district());
        tag.putInt("Visits", tag.getInt("Visits") + 1);
        changed = true;
      }
    }
    if (changed) p.syncData(DATA.get());
  }

  private Journal() {}
}
