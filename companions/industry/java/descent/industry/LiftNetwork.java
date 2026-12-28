package descent.industry;

import descent.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class LiftNetwork {
  public enum Action {
    RIDE,
    PAIR,
    FREIGHT,
    CALL,
    CREW,
    EXPRESS,
    CART,
    CABIN3,
    CABIN5,
    BULK3,
    BULK5
  }

  public record Floor(int y, String name, boolean dock) {}

  public record Directory(BlockPos panel, int current, float rpm, List<Floor> stops)
      implements CustomPacketPayload {
    static final Type<Directory> ID = new Type<>(ResourceLocation.parse("descent:directory"));

    @Override
    public Type<Directory> type() {
      return ID;
    }

    private void write(FriendlyByteBuf buf) {
      buf.writeBlockPos(panel);
      buf.writeInt(current);
      buf.writeFloat(rpm);
      buf.writeCollection(
          stops,
          (b, f) -> {
            b.writeInt(f.y);
            b.writeUtf(f.name, 48);
            b.writeBoolean(f.dock);
          });
    }

    private static Directory read(FriendlyByteBuf b) {
      return new Directory(
          b.readBlockPos(),
          b.readInt(),
          b.readFloat(),
          b.readList(v -> new Floor(v.readInt(), v.readUtf(48), v.readBoolean())));
    }
  }

  public record Request(BlockPos panel, int y, Action action) implements CustomPacketPayload {
    static final Type<Request> ID = new Type<>(ResourceLocation.parse("descent:dispatch"));

    @Override
    public Type<Request> type() {
      return ID;
    }

    private void write(FriendlyByteBuf buf) {
      buf.writeBlockPos(panel);
      buf.writeInt(y);
      buf.writeEnum(action);
    }

    private static Request read(FriendlyByteBuf buf) {
      return new Request(buf.readBlockPos(), buf.readInt(), buf.readEnum(Action.class));
    }
  }

  static void register(RegisterPayloadHandlersEvent e) {
    var r = e.registrar("2.3");
    BoreMenu.register(r);
    r.playToClient(
        Directory.ID,
        StreamCodec.ofMember(Directory::write, Directory::read),
        (dir, ctx) -> descent.industry.client.LiftScreen.open(dir));
    r.playToServer(
        Request.ID,
        StreamCodec.ofMember(Request::write, Request::read),
        (req, ctx) -> {
          if (ctx.player() instanceof ServerPlayer p) dispatch(p, req);
        });
  }

  static void open(ServerPlayer p, BlockPos panel, BlockState s) {
    var l = p.serverLevel();
    var floor = LiftPanel.floor(panel, s);
    List<Floor> stops = new ArrayList<>();
    for (var pos : Lift.stops(l, floor)) {
      var behind = panel.atY(pos.getY() + 1);
      var name = l.getBlockEntity(behind) instanceof LiftPanel.Sign sign ? sign.label() : "";
      stops.add(
          new Floor(
              pos.getY(), name, l.getBlockEntity(behind.below()) instanceof FreightDock.Store));
    }
    PacketDistributor.sendToPlayer(
        p, new Directory(panel, floor.getY(), LiftWorks.rpm(l, floor), stops));
  }

  private static final Map<ServerPlayer, Long> LAST = new WeakHashMap<>();

  public static void dispatch(ServerPlayer p, Request req) {
    var l = p.serverLevel();
    var panel = req.panel;
    if (!p.isAlive()
        || p.isSpectator()
        || p.isPassenger()
        || !p.canInteractWithBlock(panel, 0)
        || !l.hasChunkAt(panel)
        || !l.mayInteract(p, panel)
        || l.isOutsideBuildHeight(req.y)) return;
    long now = l.getGameTime();
    if (now - LAST.getOrDefault(p, now - 5) < 4) return;
    LAST.put(p, now);
    var s = l.getBlockState(panel);
    if (!s.is(LiftWorks.PANEL.get()) || !LiftPanel.connects(l, panel, s)) return;
    var floor = LiftPanel.floor(panel, s);
    var target = floor.atY(req.y);
    String result =
        req.action == Action.CALL
            ? Lift.dispatch(l, target, floor, null, Action.CALL)
            : Lift.dispatch(l, floor, target, p, req.action);
    if (result == null) LiftPanel.flash(l, panel);
    Lift.tell(p, result);
  }

  private LiftNetwork() {}
}
