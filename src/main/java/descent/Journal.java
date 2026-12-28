package descent;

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
      if (key.equals("railway")
          || key.equals("train")
          || key.equals("iron_colossus")
          || key.equals("builder")) {
        var goal =
            p.serverLevel()
                .getServer()
                .getAdvancements()
                .get(net.minecraft.resources.ResourceLocation.parse("descent:" + key));
        if (goal != null) p.getAdvancements().award(goal, "complete");
      }
      p.syncData(DATA.get());
    }
  }

  private static void kill(LivingDeathEvent e) {
    if (e.getSource().getEntity() instanceof ServerPlayer p
        && (e.getEntity() instanceof Denizens.Keeper
            || e.getEntity() instanceof Invader a && a.boss()))
      note(p, Guild.id((net.minecraft.world.entity.Mob) e.getEntity()));
  }

  static BlockPos settlement(ServerLevel l, BlockPos at) {
    if (!Gates.active(l) || !l.hasChunkAt(at)) return null;
    var start =
        l.structureManager().getStructureWithPieceAt(at, h -> h.value() instanceof Settlement);
    if (!start.isValid()) return null;
    var box = start.getBoundingBox();
    var center = box.getCenter().atY(box.minY() + 16);
    if (box.getXSpan() > 100) {
      int dx = at.getX() - center.getX();
      if (Math.abs(dx) >= 48 && at.getZ() <= center.getZ() + 9)
        return center.east(Integer.signum(dx) * 64);
      if (Math.abs(dx) > 18 || Math.abs(at.getZ() - center.getZ()) > 18) return null;
    }
    return center;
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
    var center = settlement(l, pos);
    if (center != null) {
      String key = "town." + center.asLong();
      if (!tag.contains(key) && tag.getInt("Visits") < 64) {
        var start =
            l.structureManager().getStructureWithPieceAt(pos, h -> h.value() instanceof Settlement);
        tag.putInt(key, ((Settlement) start.getStructure()).district());
        tag.putInt("Visits", tag.getInt("Visits") + 1);
        changed = true;
      }
    }
    if (changed) p.syncData(DATA.get());
  }

  private Journal() {}
}
