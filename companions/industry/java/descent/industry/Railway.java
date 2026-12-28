package descent.industry;

import static descent.industry.Industry.*;
import static descent.industry.Industry.Kind.*;

import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.registries.*;

public final class Railway {
  static DeferredBlock<Block> lining, lamp;
  static DeferredItem<Item> upgrade;

  static void register(
      IEventBus bus, DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    lining = blocks.registerSimpleBlock("tunnel_lining", LiftWorks.metal());
    lamp = blocks.registerSimpleBlock("tunnel_lamp", LiftWorks.metal().lightLevel(s -> 15));
    items.registerSimpleBlockItem(lining);
    items.registerSimpleBlockItem(lamp);
    upgrade = items.registerSimpleItem("gearbox_upgrade", new Item.Properties().stacksTo(1));
    items.registerSimpleItem("rail_pass", new Item.Properties().stacksTo(1));
    Transit.register();
  }

  static boolean borer(Kind kind) {
    return kind == HORIZONTAL_BORER || kind == TRACK_LAYER;
  }

  static boolean processor(Kind kind) {
    return kind == CRUSHER || kind == INDUSTRIAL_SMELTER;
  }

  static boolean special(Kind kind) {
    return kind.ordinal() >= HORIZONTAL_BORER.ordinal();
  }

  static Block track() {
    return IndustryMod.CREATE
        ? BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:track"))
        : Blocks.RAIL;
  }

  static BlockState rail(Direction d) {
    boolean x = d.getAxis() == Direction.Axis.X;
    return IndustryMod.CREATE
        ? CreateWinch.straight(track().defaultBlockState(), x)
        : Blocks.RAIL
            .defaultBlockState()
            .setValue(
                BlockStateProperties.RAIL_SHAPE, x ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
  }

  static boolean accepts(Kind k, int slot, ItemStack s) {
    if (k == BUILDERS_YARD)
      return slot == 0 && s.is(Items.STONE_BRICKS)
          || slot == 1 && s.is(Items.IRON_INGOT)
          || slot == 2 && s.is(Items.BREAD);
    if (processor(k))
      return slot == 0 && (s.is(Items.COAL) || s.is(Items.CHARCOAL))
          || slot == 1 && product(k, s) != null
          || slot == 2 && s.is(upgrade.get());
    if (!borer(k)) return false;
    return switch (slot) {
      case 0 -> !IndustryMod.CREATE && (s.is(Items.COAL) || s.is(Items.CHARCOAL));
      case 1 -> k == HORIZONTAL_BORER && s.is(BRACE.get().asItem());
      case 2 -> s.is(track().asItem());
      case 3 -> s.is(upgrade.get());
      default -> false;
    };
  }

  static String report(Works w) {
    return w.status
        + "  /  "
        + w.depth
        + " m  •  Braces "
        + w.stock.getStackInSlot(1).getCount()
        + "  Rails "
        + w.stock.getStackInSlot(2).getCount();
  }

  static boolean offer(Works w, ServerPlayer p, ItemStack held) {
    if (w.kind == DEPOT && held.is(Links.item("rail_pass"))) {
      Transit.dispatch(w, p);
      return true;
    }
    if (w.kind == BUILDERS_YARD) Town.claim(w, p);
    return false;
  }

  static boolean use(Works w, ServerPlayer p) {
    var l = p.serverLevel();
    if (borer(w.kind)) {
      BoreMenu.open(p, w);
      return true;
    }
    if (w.kind == DEPOT) {
      Transit.dispatch(w, p.isShiftKeyDown() ? null : p);
      if (p.isShiftKeyDown()) say(p, w.status);
      return true;
    }
    if (w.kind == CALL_BUTTON) {
      var at = w.getBlockPos().relative(w.getBlockState().getValue(FACE)).below();
      if (l.hasChunkAt(at) && l.getBlockState(at).is(IndustryMod.STATION.get())) {
        Lift.tell(p, Lift.call(l, at));
        w.active(true);
        w.wake(16);
      } else say(p, "Face the station from one block behind and one up");
      return true;
    }
    if (w.kind == BUILDERS_YARD) {
      Town.claim(w, p);
      say(p, w.status);
      w.wake(2);
      return true;
    }
    if (w.kind == RAIL_SIGNAL || w.kind == RAIL_SWITCH) {
      w.wake(1);
      say(p, w.status);
      return true;
    }
    return false;
  }

  static void tick(ServerLevel l, Works w) {
    switch (w.kind) {
      case DEPOT -> {
        w.active(false);
        int until = 600 - (int) (l.getGameTime() % 600);
        if (until == 600 && !l.hasNeighborSignal(w.getBlockPos())) {
          var bin = Transit.bin(l, w.getBlockPos(), WAREHOUSE);
          if (bin != null
              && !Transit.store(l, bin, WAREHOUSE).received
              && Transit.dispatch(w, null)) return;
        }
        w.wake(Math.min(until, 100));
      }
      case BUILDERS_YARD -> Town.build(l, w);
      case CALL_BUTTON -> w.active(false);
      case RAIL_SIGNAL, RAIL_SWITCH -> Transit.signal(l, w);
      case CRUSHER, INDUSTRIAL_SMELTER -> process(l, w);
      default -> {}
    }
  }

  static Item product(Kind kind, ItemStack s) {
    if (kind == INDUSTRIAL_SMELTER) return Works.ingot(s);
    if (s.is(Items.IRON_ORE) || s.is(Items.DEEPSLATE_IRON_ORE)) return Items.RAW_IRON;
    if (s.is(Items.GOLD_ORE) || s.is(Items.DEEPSLATE_GOLD_ORE)) return Items.RAW_GOLD;
    if (s.is(Items.COPPER_ORE) || s.is(Items.DEEPSLATE_COPPER_ORE)) return Items.RAW_COPPER;
    for (int i = 0; i < 7; i++)
      if (s.is(Descent.ore(i).asItem()))
        return Links.item(
            BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().replace("_ore", "_shard"));
    return null;
  }

  static void process(ServerLevel l, Works w) {
    var s = w.stock;
    var in = s.getStackInSlot(1);
    var item = product(w.kind, in);
    float speed = w.speed(l);
    int batch = w.kind == CRUSHER ? 1 : Math.min(4, in.getCount());
    if (item == null || speed == 0 || speed < 0 && w.heat == 0 && s.getStackInSlot(0).isEmpty()) {
      w.status = item == null ? "Load ore or raw metal" : "Supply power";
      w.active(false);
      return;
    }
    var result = new ItemStack(item, w.kind == CRUSHER ? 2 : batch);
    if (!s.insertItem(3, result, true).isEmpty()) {
      w.status = "Output full";
      w.active(false);
      return;
    }
    if (speed < 0) {
      if (w.heat == 0) {
        s.extractItem(0, 1, false);
        w.heat = 4;
      }
      w.heat--;
    }
    s.extractItem(1, batch, false);
    s.insertItem(3, result, false);
    w.active(true);
    w.status = "Processing";
    w.wake((speed > 0 ? 20 : 80) / (s.getStackInSlot(2).isEmpty() ? 1 : 2));
  }

  static String cut(ServerLevel l, ServerPlayer p, Works w) {
    boolean bore = w.kind == HORIZONTAL_BORER;
    var dir = w.getBlockState().getValue(FACE);
    var side = dir.getClockWise();
    int r = w.profile + 3, top = w.profile == 0 ? 5 : 7, tracks = w.profile == 2 ? 2 : 1;
    var center = w.getBlockPos().relative(dir, w.depth + 1);
    if (!l.hasChunkAt(center)
        || l.isOutsideBuildHeight(center.below(2))
        || l.isOutsideBuildHeight(center.above(top + 1))) return "End of loaded terrain";
    if (w.stock.getStackInSlot(2).getCount() < tracks)
      return IndustryMod.CREATE ? "Load Create Train Tracks" : "Load rails";
    if (bore && w.stock.getStackInSlot(1).isEmpty()) return "Load Shaft Braces";
    if (!l.getEntitiesOfClass(
            Entity.class,
            new AABB(center.relative(side, -r).below())
                .minmax(new AABB(center.relative(side, r).above(top))),
            e ->
                e.isAlive()
                    && !e.isSpectator()
                    && !(e instanceof net.minecraft.world.entity.item.ItemEntity))
        .isEmpty()) return "Tunnel occupied";
    var before = new LinkedHashMap<BlockPos, BlockState>();
    var after = new LinkedHashMap<BlockPos, BlockState>();
    var tool = new ItemStack(Items.DIAMOND_PICKAXE);
    for (int x = -r; x <= r; x++) {
      boolean lane = tracks == 2 ? Math.abs(x) == 2 : x == 0;
      if (!bore && !lane) continue;
      var base = center.relative(side, x);
      if (!l.hasChunkAt(base)
          || !l.getWorldBorder().isWithinBounds(base)
          || !l.hasChunkAt(base.relative(dir))
          || !l.hasChunkAt(base.relative(dir.getOpposite()))) return "Unloaded edge";
      if (!bore && !l.getBlockState(base.below()).isFaceSturdy(l, base.below(), Direction.UP))
        return "Track needs support";
      if (bore && l.getBlockState(base.above(top + 1)).getBlock() instanceof FallingBlock)
        return "Loose roof";
      for (int y = bore ? -1 : 0; y <= (bore ? top : 2); y++) {
        var b = base.above(y);
        var s = l.getBlockState(b);
        for (Direction n : Direction.values()) {
          var neighbor = b.relative(n);
          if (!l.hasChunkAt(neighbor) || !l.getFluidState(neighbor).isEmpty())
            return "Fluid or loaded edge";
        }
        if (!s.getFluidState().isEmpty() || !l.mayInteract(p, b)) return "Fluid or protected";
        if (!s.isAir()
            && (!bore
                || s.hasBlockEntity()
                || s.getDestroySpeed(l, b) < 0
                || !w.rock(s)
                || s.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(s)))
          return "Obstacle " + b.toShortString();
        if (!bore && y > 0) continue;
        var next = Blocks.AIR.defaultBlockState();
        if (bore && (Math.abs(x) == r || y == -1 || y == top))
          next = (y == top && x == 0 && w.depth % 5 == 0 ? lamp : lining).get().defaultBlockState();
        if (lane && y == 0) next = rail(dir);
        if (!s.isAir()
            && NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, b, s, p)).isCanceled())
          return "Protected";
        before.put(b, s);
        after.put(b, next);
      }
    }
    var buffer = new ItemStackHandler(w.stock.getSlots() - 4);
    for (int i = 0; i < buffer.getSlots(); i++)
      buffer.setStackInSlot(i, w.stock.getStackInSlot(i + 4).copy());
    for (var entry : before.entrySet()) {
      if (entry.getValue().isAir()) continue;
      for (var drop : Block.getDrops(entry.getValue(), l, entry.getKey(), null, p, tool))
        if (!ItemHandlerHelper.insertItemStacked(buffer, drop, false).isEmpty())
          return "Output full";
    }
    if (w.isRemoved() || !w.getBlockState().getValue(ON)) return "Stopped";
    for (var entry : before.entrySet())
      if (l.getBlockState(entry.getKey()) != entry.getValue()) return "Terrain changed";
    for (var entry : after.entrySet()) {
      var pos = entry.getKey();
      var state = entry.getValue();
      if (state == before.get(pos)) continue;
      l.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
      if (state.is(track())) l.scheduleTick(pos, state.getBlock(), 2);
    }
    for (int i = 0; i < buffer.getSlots(); i++)
      w.stock.setStackInSlot(i + 4, buffer.getStackInSlot(i));
    w.stock.extractItem(2, tracks, false);
    if (bore) w.stock.extractItem(1, 1, false);
    w.depth++;
    Links.note(p, "railway");
    return null;
  }

  private Railway() {}
}
