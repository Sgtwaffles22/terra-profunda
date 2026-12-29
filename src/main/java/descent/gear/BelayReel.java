package descent.gear;

import java.util.function.Supplier;
import net.minecraft.core.*;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.*;

/** A transient line belongs to its wearer. No ticking list, saved anchor, tickets or teleport. */
public final class BelayReel extends Item {
  private static final DeferredRegister<AttachmentType<?>> TYPES =
      DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "descent");
  private static final Supplier<AttachmentType<Line>> LINE =
      TYPES.register("belay", () -> AttachmentType.builder(Line::new).build());

  public static final class Line {
    public final BlockPos block;
    public final Direction face;
    public final double start;
    public final InteractionHand hand;
    int paid;
    boolean warned;

    Line() {
      this(BlockPos.ZERO, Direction.UP, 0, InteractionHand.MAIN_HAND);
    }

    Line(BlockPos block, Direction face, double start, InteractionHand hand) {
      this.block = block.immutable();
      this.face = face;
      this.start = start;
      this.hand = hand;
    }

    public Vec3 end() {
      return Vec3.atCenterOf(block).relative(face, .51);
    }
  }

  public record Rope(int wearer, BlockPos anchor, int face, double start, boolean off)
      implements CustomPacketPayload {
    static final Type<Rope> TYPE = new Type<>(Equipment.id("rope"));

    public Type<Rope> type() {
      return TYPE;
    }
  }

  public static Line line(Player p) {
    return p.getExistingDataOrNull(LINE);
  }

  static void packets(PayloadRegistrar r) {
    r.playToClient(
        Rope.TYPE,
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            Rope::wearer,
            BlockPos.STREAM_CODEC,
            Rope::anchor,
            ByteBufCodecs.VAR_INT,
            Rope::face,
            ByteBufCodecs.DOUBLE,
            Rope::start,
            ByteBufCodecs.BOOL,
            Rope::off,
            Rope::new),
        (pkt, c) -> {
          var target = c.player().level().getEntity(pkt.wearer());
          if (!(target instanceof Player p)) return;
          if (pkt.face() < 0) p.removeData(LINE);
          else
            p.setData(
                LINE,
                new Line(
                    pkt.anchor(),
                    Direction.from3DDataValue(pkt.face()),
                    pkt.start(),
                    pkt.off() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
        });
  }

  static void register(IEventBus bus) {
    TYPES.register(bus);
    NeoForge.EVENT_BUS.addListener(BelayReel::died);
    NeoForge.EVENT_BUS.addListener(BelayReel::left);
    NeoForge.EVENT_BUS.addListener(BelayReel::moved);
  }

  private static void left(PlayerEvent.PlayerLoggedOutEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) p.removeData(LINE);
  }

  private static void moved(PlayerEvent.PlayerChangedDimensionEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) release(p);
  }

  private static void died(LivingDeathEvent e) {
    if (e.getEntity() instanceof ServerPlayer p) release(p);
  }

  private static Rope message(Player p, Line l) {
    return new Rope(
        p.getId(), l.block, l.face.get3DDataValue(), l.start, l.hand == InteractionHand.OFF_HAND);
  }

  static void sync(ServerPlayer p, ServerPlayer v) {
    var l = line(p);
    if (l != null && !(v instanceof FakePlayer)) PacketDistributor.sendToPlayer(v, message(p, l));
  }

  BelayReel() {
    super(new Properties().durability(256).rarity(Rarity.RARE));
  }

  @Override
  public boolean isValidRepairItem(ItemStack tool, ItemStack mat) {
    return mat.is(Equipment.item("verdite_plate"));
  }

  @Override
  public int getUseDuration(ItemStack stack, LivingEntity e) {
    return 72000;
  }

  @Override
  public UseAnim getUseAnimation(ItemStack stack) {
    return UseAnim.NONE;
  }

  private static boolean clear(Level level, Vec3 first, Vec3 last) {
    // Even rays on the chunk edge must only visit chunks already accessible to players.
    int x0 = (int) Math.floor(Math.min(first.x, last.x) - .001) >> 4,
        x1 = (int) Math.floor(Math.max(first.x, last.x) + .001) >> 4;
    int z0 = (int) Math.floor(Math.min(first.z, last.z) - .001) >> 4,
        z1 = (int) Math.floor(Math.max(first.z, last.z) + .001) >> 4;
    for (int x = x0; x <= x1; x++)
      for (int z = z0; z <= z1; z++)
        if (level.getChunkSource().getChunkNow(x, z) == null) return false;
    return true;
  }

  private static boolean sturdy(Level l, BlockPos pos, Direction face) {
    if (!l.getWorldBorder().isWithinBounds(pos) || !l.isLoaded(pos)) return false;
    var s = l.getBlockState(pos);
    return s.getFluidState().isEmpty() && s.isFaceSturdy(l, pos, face);
  }

  private static ItemStack string(Player p) {
    var other = p.getOffhandItem();
    if (other.is(Items.STRING)) return other;
    for (var i : p.getInventory().items) if (i.is(Items.STRING)) return i;
    return ItemStack.EMPTY;
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
    var stack = p.getItemInHand(hand);
    if (!stack.is(this) || !eligible(p) || p.isUsingItem() || p.getCooldowns().isOnCooldown(this))
      return InteractionResultHolder.fail(stack);
    Vec3 from = p.getEyePosition(), to = from.add(p.getViewVector(1f).scale(8));
    if (!clear(level, from, to)) return InteractionResultHolder.fail(stack);
    var hit =
        level.clip(
            new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    BlockPos pos = hit.getBlockPos();
    if (hit.getType() != HitResult.Type.BLOCK
        || hit.isInside()
        || from.distanceToSqr(hit.getLocation()) > 64.00001
        || !sturdy(level, pos, hit.getDirection())
        || !level.mayInteract(p, pos)) {
      if (!level.isClientSide) Instruments.tell(p, "anchor");
      return InteractionResultHolder.fail(stack);
    }
    ItemStack cord = string(p);
    if (cord.isEmpty() && !p.hasInfiniteMaterials()) {
      if (!level.isClientSide) Instruments.tell(p, "string");
      return InteractionResultHolder.fail(stack);
    }
    p.startUsingItem(hand);
    if (!p.isUsingItem() || p.getUsedItemHand() != hand) return InteractionResultHolder.fail(stack);
    var l = new Line(pos, hit.getDirection(), p.getY(), hand);
    p.setData(LINE, l);
    if (p instanceof ServerPlayer sp) {
      if (!p.hasInfiniteMaterials()) cord.shrink(1);
      if (!(p instanceof FakePlayer))
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, message(p, l));
      Instruments.sound(p, SoundEvents.CHAIN_PLACE, 1.25f);
      Instruments.tell(p, "latched");
    }
    limit(p);
    return InteractionResultHolder.consume(stack);
  }

  private static boolean eligible(Player p) {
    return p.isAlive()
        && !p.isSpectator()
        && !p.isPassenger()
        && !p.isFallFlying()
        && !p.isSleeping()
        && !p.getAbilities().flying
        && !p.isInWaterOrBubble()
        && !p.isInLava();
  }

  private static void detach(Player p) {
    if (p.removeData(LINE) != null && p instanceof ServerPlayer sp && !(sp instanceof FakePlayer))
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(
          sp, new Rope(p.getId(), BlockPos.ZERO, -1, 0, false));
  }

  public static void release(Player p) {
    if (line(p) == null) return;
    detach(p);
    if (p.isUsingItem()
        && (p.getUseItem().isEmpty() || p.getUseItem().getItem() instanceof BelayReel))
      p.stopUsingItem();
  }

  @Override
  public void onStopUsing(ItemStack stack, LivingEntity who, int left) {
    if (who instanceof Player p) detach(p);
  }

  @Override
  public void releaseUsing(ItemStack s, Level l, LivingEntity who, int left) {
    if (who instanceof Player p) detach(p);
  }

  @Override
  public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity who) {
    if (who instanceof Player p) detach(p);
    return s;
  }

  private static void limit(Player p) {
    // Apply the same fall-speed cap on each logical side. Never add upward velocity.
    Vec3 v = p.getDeltaMovement();
    double maxDown = p.isShiftKeyDown() ? -.045 : -.215;
    if (v.y < maxDown) p.setDeltaMovement(v.x, maxDown, v.z);
    p.resetFallDistance();
  }

  @Override
  public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
    if (!(user instanceof Player p)) return;
    var l = line(p);
    if (l == null) {
      if (!level.isClientSide) p.stopUsingItem();
      return;
    }
    double dx = p.getX() - l.block.getX() - .5, dz = p.getZ() - l.block.getZ() - .5;
    if (!eligible(p)
        || p.getItemInHand(l.hand) != stack
        || p.getUsedItemHand() != l.hand
        || !stack.is(this)
        || dx * dx + dz * dz > 100
        || !sturdy(level, l.block, l.face)
        || !clear(level, l.end(), p.position())) {
      release(p);
      return;
    }
    double down = Math.max(0, l.start - p.getY());
    if (p instanceof ServerPlayer sp) {
      int wear = Math.min(8, (int) Math.floor(down / 4));
      if (wear > l.paid) {
        stack.hurtAndBreak(wear - l.paid, p, LivingEntity.getSlotForHand(l.hand));
        l.paid = wear;
        if (stack.isEmpty()) {
          release(p);
          return;
        }
      }
      if (!l.warned && down >= 26) {
        l.warned = true;
        Instruments.tell(p, "six");
        Instruments.sound(p, SoundEvents.CHAIN_BREAK, 1.6f);
      }
      if (down >= 32) {
        Instruments.tell(p, "end");
        p.getCooldowns().addCooldown(this, 12);
        release(sp);
        return;
      }
    }
    if (down < 32) limit(p);
  }
}
