package descent.gear;

import descent.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class Instruments {
  private Instruments() {}

  static void tell(Player p, String key, Object... args) {
    p.displayClientMessage(Component.translatable("descent.gear." + key, args), true);
  }

  static void sound(Player p, SoundEvent sound, float pitch) {
    p.level().playSound(null, p.blockPosition(), sound, SoundSource.PLAYERS, .55f, pitch);
  }

  public static final class Pattern extends Item {
    Pattern() {
      super(new Properties());
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
      var p = ctx.getPlayer();
      if (p == null || !ctx.getLevel().getBlockState(ctx.getClickedPos()).is(Descent.PRISM.get()))
        return InteractionResult.PASS;
      if (p instanceof ServerPlayer sp
          && !charge(sp, ctx.getHand(), ctx.getClickedPos(), ctx.getClickedFace()))
        return InteractionResult.FAIL;
      return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }
  }

  public static boolean charge(ServerPlayer p, InteractionHand hand, BlockPos pos, Direction face) {
    var stack = p.getItemInHand(hand);
    var level = p.serverLevel();
    if (!stack.is(Equipment.item("inlay_pattern"))
        || !p.isAlive()
        || p.isSpectator()
        || !level.isLoaded(pos)
        || !p.canInteractWithBlock(pos, 0)
        || !level.mayInteract(p, pos)
        || !p.mayUseItemAt(pos, face, stack)
        || !level.getBlockState(pos).is(Descent.PRISM.get())) return false;
    if (level.dimension() != Level.OVERWORLD
        || level.getMinBuildHeight() != Depth.BEYOND
        || !(level.getChunkSource().getGenerator().getBiomeSource() instanceof Strata)
        || pos.getY() > -2002) {
      tell(p, "deeper");
      return false;
    }
    int n = Math.min(stack.getCount(), 4);
    var charged = new ItemStack(Equipment.item("echo_pattern"), n);
    if (stack.getCount() == n) p.setItemInHand(hand, charged);
    else {
      // Preserve every pattern with a full inventory, including an offhand stack.
      int room = 0;
      for (var slot : p.getInventory().items)
        if (slot.isEmpty() || ItemStack.isSameItemSameComponents(slot, charged))
          room += charged.getMaxStackSize() - slot.getCount();
      if (room < n) {
        tell(p, "full");
        return false;
      }
      stack.shrink(n);
      p.getInventory().placeItemBackInInventory(charged);
    }
    sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.25f);
    tell(p, "charged", n);
    return true;
  }

  public enum Contact {
    SOLID,
    FLUID,
    DEEPER,
    UNKNOWN
  }

  public record Reading(Contact kind, int distance) {}

  /** Search the column immediately below a point, never advancing chunk status. */
  public static Reading read(Level level, BlockPos above) {
    var c = level.getChunkSource().getChunkNow(above.getX() >> 4, above.getZ() >> 4);
    if (c == null || !level.getWorldBorder().isWithinBounds(above))
      return new Reading(Contact.UNKNOWN, 0);
    var p = above.mutable();
    for (int i = 1; i <= 256; i++) {
      p.move(Direction.DOWN);
      if (level.isOutsideBuildHeight(p)) return new Reading(Contact.UNKNOWN, 0);
      var s = c.getBlockState(p);
      if (!s.getFluidState().isEmpty()) return new Reading(Contact.FLUID, i);
      if (!s.isAir() && !s.getCollisionShape(c, p, CollisionContext.empty()).isEmpty())
        return new Reading(Contact.SOLID, i);
    }
    return new Reading(Contact.DEEPER, 256);
  }

  public static final class Gauge extends Item {
    Gauge() {
      super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand hand) {
      var stack = p.getItemInHand(hand);
      if (p instanceof ServerPlayer sp) {
        if (sp.getCooldowns().isOnCooldown(this) || !Abilities.ready(sp, "gauge"))
          return InteractionResultHolder.fail(stack);
        Vec3 forward = p.getLookAngle();
        double reach = Mth.clamp(2.75 * Math.hypot(forward.x, forward.z), 0, 2.75);
        Vec3 offset = new Vec3(forward.x, 0, forward.z).normalize().scale(reach);
        var start = BlockPos.containing(p.position().add(offset));
        var result = read(l, start);
        tell(
            p,
            "reading." + result.kind().name().toLowerCase(java.util.Locale.ROOT),
            result.distance(),
            start.getX(),
            start.getZ());
        sp.getCooldowns().addCooldown(this, 40);
        Abilities.waitFor(sp, "gauge", 40);
        sound(p, SoundEvents.NOTE_BLOCK_HAT.value(), 1.65f);
      }
      return InteractionResultHolder.sidedSuccess(stack, l.isClientSide);
    }
  }

  public static final class Visor extends ArmorItem {
    Visor(Holder<ArmorMaterial> material) {
      super(
          material,
          Type.HELMET,
          new Properties().durability(Type.HELMET.getDurability(37)).rarity(Rarity.EPIC));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
      Player p = ctx.getPlayer();
      if (p == null || !p.isShiftKeyDown()) return InteractionResult.PASS;
      var level = ctx.getLevel();
      var pos = ctx.getClickedPos();
      if (p.isSpectator()
          || !level.isLoaded(pos)
          || !level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP))
        return InteractionResult.FAIL;
      if (p instanceof ServerPlayer sp) {
        if (!p.canInteractWithBlock(pos, 0) || !level.mayInteract(sp, pos))
          return InteractionResult.FAIL;
        mark(ctx.getItemInHand(), level, pos);
        tell(p, "marked", pos.getX(), pos.getY(), pos.getZ());
        sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, .92f);
      }
      return InteractionResult.sidedSuccess(level.isClientSide);
    }
  }

  public static void mark(ItemStack stack, Level level, BlockPos pos) {
    CustomData.update(
        DataComponents.CUSTOM_DATA,
        stack,
        tag -> {
          tag.putString("descent_dimension", level.dimension().location().toString());
          tag.putLong("descent_ledge", pos.asLong());
        });
  }

  public static BlockPos marker(ItemStack stack, Level level) {
    var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    if (!tag.contains("descent_ledge", 4)
        || !tag.getString("descent_dimension").equals(level.dimension().location().toString()))
      return null;
    return BlockPos.of(tag.getLong("descent_ledge"));
  }

  static void locate(Player p, ItemStack stack) {
    var target = marker(stack, p.level());
    if (target == null) {
      tell(p, "unmarked");
      return;
    }
    double dx = target.getX() + .5 - p.getX(), dz = target.getZ() + .5 - p.getZ();
    long distance = Math.round(Math.hypot(dx, dz));
    int index = Math.floorMod((int) Math.round(Math.atan2(dx, -dz) * 4 / Math.PI), 8);
    String dir =
        distance == 0 ? "•" : new String[] {"N", "NE", "E", "SE", "S", "SW", "W", "NW"}[index];
    int rise = target.getY() + 1 - p.getBlockY();
    tell(p, "direction", dir, distance, (rise > 0 ? "+" : "") + rise);
  }
}
