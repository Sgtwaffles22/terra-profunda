package descent.exploration;

import com.mojang.serialization.Codec;
import descent.*;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.*;

public final class FieldGuide extends Item {
  private static DeferredItem<FieldGuide> book;
  // Absent until login. False means waiting for a slot, true means delivered in this save.
  private static Supplier<AttachmentType<Boolean>> received;

  static void register(
      DeferredRegister.Items items, DeferredRegister<AttachmentType<?>> attachments) {
    book = items.register("field_guide", () -> new FieldGuide(new Item.Properties().stacksTo(1)));
    received =
        attachments.register(
            "guide_received",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());
    NeoForge.EVENT_BUS.addListener(FieldGuide::login);
  }

  private static void login(PlayerEvent.PlayerLoggedInEvent event) {
    if (!(event.getEntity() instanceof ServerPlayer p)
        || p.isFakePlayer()
        || !Gates.active(p.serverLevel().getServer().overworld())
        || p.getData(received)) return;
    if (!deliver(p)) p.displayClientMessage(Component.translatable("descent.guide.wait"), false);
  }

  static void retry(ServerPlayer p) {
    if (p.tickCount % 20 == 0
        && Boolean.FALSE.equals(p.getExistingDataOrNull(received))
        && p.isAlive()) deliver(p);
  }

  private static boolean deliver(ServerPlayer p) {
    var inv = p.getInventory();
    // Creative can report a successful add even when no space is available.
    if (!inv.contains(stack -> stack.is(book.get()))) {
      if (inv.getFreeSlot() < 0 || !p.addItem(new ItemStack(book.get()))) return false;
      p.displayClientMessage(Component.translatable("descent.guide.welcome"), true);
    }
    p.setData(received, true);
    return true;
  }

  private FieldGuide(Properties props) {
    super(props);
  }

  @Override
  public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
    if (level.isClientSide) descent.exploration.client.GuideReader.open(player);
    return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
  }

  @Override
  public void appendHoverText(
      ItemStack stack, TooltipContext context, java.util.List<Component> lines, TooltipFlag flag) {
    lines.add(
        Component.translatable("descent.guide.tip").withStyle(net.minecraft.ChatFormatting.GRAY));
  }
}
