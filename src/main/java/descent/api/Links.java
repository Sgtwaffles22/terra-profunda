package descent.api;

import descent.Gates;
import java.util.UUID;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Optional services. Providers install their own callbacks at mod construction. Only Minecraft
 * types cross JAR boundaries. No lookup forces chunks to load.
 */
public final class Links {
  private Links() {}

  public static ResourceLocation key(String name) {
    return ResourceLocation.parse(name.contains(":") ? name : "descent:" + name);
  }

  public static Item item(String name) {
    return BuiltInRegistries.ITEM.get(key(name));
  }

  public static Block block(String name) {
    return BuiltInRegistries.BLOCK.get(key(name));
  }

  public static Mob mob(String name, ServerLevel level) {
    var type = BuiltInRegistries.ENTITY_TYPE.getOptional(key(name));
    return type.isPresent() && type.get().create(level) instanceof Mob mob ? mob : null;
  }

  public static volatile Supplier<Block> bloom = () -> Blocks.BROWN_MUSHROOM;

  public interface Resident {
    int job();

    void settle(BlockPos pos);

    void victory(ServerPlayer player);
  }

  public interface Raider {
    boolean boss();

    void defendAgainst(BlockPos pos, UUID guard, UUID player);
  }

  public interface Transport {
    void dispatch(ServerPlayer p, BlockPos home, int job);

    void price(ServerLevel l, BlockPos home, MerchantOffers offers);

    BlockState track(BlockState state);

    BlockState outlet(BlockState state);

    void station(WorldGenLevel level, BlockPos pos, boolean dir);
  }

  public static volatile Transport transport;

  public interface Log {
    CompoundTag read(ServerPlayer p);

    void sync(ServerPlayer p);

    void note(ServerPlayer p, String key);
  }

  public static volatile Log log;

  public static void note(ServerPlayer p, String key) {
    if (log != null) log.note(p, key);
    var goal = p.serverLevel().getServer().getAdvancements().get(key(key));
    if (goal != null && goal.value().criteria().containsKey("complete"))
      p.getAdvancements().award(goal, "complete");
  }

  public static BlockPos settlement(ServerLevel l, BlockPos at) {
    if (!Gates.active(l) || !l.hasChunkAt(at)) return null;
    var start =
        l.structureManager()
            .getStructureWithPieceAt(
                at, h -> h.value() instanceof Landmark site && site.district() >= 0);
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
}
