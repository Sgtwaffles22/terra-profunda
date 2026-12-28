package descent.industry;

import descent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class BoreMenu {
  public record View(
      BlockPos at, int profile, boolean running, String report, String supplies, boolean initial)
      implements CustomPacketPayload {
    static final Type<View> ID = new Type<>(ResourceLocation.parse("descent:cut_view"));

    public Type<View> type() {
      return ID;
    }

    void write(FriendlyByteBuf b) {
      b.writeBlockPos(at);
      b.writeByte(profile);
      b.writeBoolean(running);
      b.writeUtf(report);
      b.writeUtf(supplies);
      b.writeBoolean(initial);
    }

    static View read(FriendlyByteBuf b) {
      return new View(
          b.readBlockPos(),
          b.readByte(),
          b.readBoolean(),
          b.readUtf(),
          b.readUtf(),
          b.readBoolean());
    }
  }

  public record Select(BlockPos at, int action) implements CustomPacketPayload {
    static final Type<Select> ID = new Type<>(ResourceLocation.parse("descent:cut_select"));

    public Type<Select> type() {
      return ID;
    }

    void write(FriendlyByteBuf b) {
      b.writeBlockPos(at);
      b.writeByte(action);
    }

    static Select read(FriendlyByteBuf b) {
      return new Select(b.readBlockPos(), b.readByte());
    }
  }

  static void register(PayloadRegistrar r) {
    r.playToClient(
        View.ID,
        StreamCodec.ofMember(View::write, View::read),
        (view, ctx) -> descent.industry.client.BoreScreen.open(view));
    r.playToServer(
        Select.ID,
        StreamCodec.ofMember(Select::write, Select::read),
        (req, ctx) -> {
          if (ctx.player() instanceof ServerPlayer p) apply(p, req);
        });
  }

  static void open(ServerPlayer p, Industry.Works w) {
    reply(p, w, true);
  }

  static void reply(ServerPlayer p, Industry.Works w, boolean initial) {
    var s = w.stock;
    PacketDistributor.sendToPlayer(
        p,
        new View(
            w.getBlockPos(),
            w.profile,
            w.getBlockState().getValue(Industry.ON),
            w.status + "    /    " + w.depth + " m",
            "Rails "
                + s.getStackInSlot(2).getCount()
                + "    Braces "
                + s.getStackInSlot(1).getCount()
                + "    "
                + (IndustryMod.CREATE
                    ? Math.max(0, (int) w.speed(p.serverLevel())) + " RPM"
                    : "Coal " + s.getStackInSlot(0).getCount())
                + (s.getStackInSlot(3).isEmpty() ? "" : "    ×2"),
            initial));
  }

  public static void apply(ServerPlayer p, Select req) {
    var l = p.serverLevel();
    int a = req.action;
    if (a < 0
        || a > 6
        || !p.isAlive()
        || !l.hasChunkAt(req.at)
        || !p.canInteractWithBlock(req.at, 0)
        || !(l.getBlockEntity(req.at) instanceof Industry.Works w)
        || !Railway.borer(w.kind)
        || !w.claim(p)) return;
    boolean on = w.getBlockState().getValue(Industry.ON);
    if (a < 3 && !on) {
      w.profile = a;
      w.status = "Ready";
      w.setChanged();
    } else if (a == 3 && !on) {
      w.active(true);
      w.wake(2);
      w.status = "Starting";
    } else if (a == 4 && on) w.stop(l, "Stopped");
    else if (a == 5) {
      for (int i = w.first(); i < w.stock.getSlots(); i++)
        if (!w.stock.getStackInSlot(i).isEmpty()) {
          var s = w.stock.getStackInSlot(i);
          var inv = p.getInventory();
          while (!s.isEmpty()) {
            int slot = inv.getSlotWithRemainingSpace(s);
            if (slot < 0) slot = inv.getFreeSlot();
            if (slot < 0) break;
            var dest = inv.getItem(slot);
            int count =
                dest.isEmpty()
                    ? s.getCount()
                    : Math.min(s.getCount(), dest.getMaxStackSize() - dest.getCount());
            if (count <= 0) break;
            var taken = w.stock.extractItem(i, count, false);
            if (dest.isEmpty()) inv.setItem(slot, taken);
            else dest.grow(taken.getCount());
            inv.setChanged();
            s = w.stock.getStackInSlot(i);
          }
          if (!s.isEmpty()) break;
        }
    }
    reply(p, w, false);
  }
}
