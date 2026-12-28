package descent.industry;

import com.mojang.serialization.MapCodec;
import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.common.*;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.*;
import net.neoforged.neoforge.registries.*;

public final class Industry {
  public enum Kind {
    DRILL_RIG,
    TUNNEL_BORER,
    ROLLER_BELT,
    WORKSHOP,
    ROTARY_HEAD,
    HORIZONTAL_BORER,
    TRACK_LAYER,
    CRUSHER,
    INDUSTRIAL_SMELTER,
    DEPOT,
    BUILDERS_YARD,
    RAIL_SIGNAL,
    RAIL_SWITCH,
    CALL_BUTTON,
    WAREHOUSE,
    FREIGHT_PLATFORM
  }

  public static final Map<Kind, DeferredBlock<Machine>> blocks = new EnumMap<>(Kind.class);
  public static DeferredHolder<BlockEntityType<?>, BlockEntityType<Works>> TYPE;
  static DeferredBlock<Block> BRACE;
  static DeferredItem<Item> BILL;
  public static final BooleanProperty ON = BlockStateProperties.LIT;
  public static final DirectionProperty FACE = BlockStateProperties.HORIZONTAL_FACING;

  public static Block block(Kind k) {
    return blocks.get(k).get();
  }

  static void register(
      IEventBus bus, DeferredRegister.Blocks registry, DeferredRegister.Items items) {
    for (Kind k : Kind.values()) {
      var b =
          registry.registerBlock(
              k.name().toLowerCase(Locale.ROOT),
              p -> new Machine(p, k),
              LiftWorks.metal().noOcclusion().lightLevel(s -> s.getValue(ON) ? 10 : 2));
      blocks.put(k, b);
      if (k != Kind.ROTARY_HEAD) items.registerSimpleBlockItem(b);
    }
    TYPE =
        LiftWorks.TYPES.register(
            "industrial",
            () ->
                BlockEntityType.Builder.of(
                        Works::new,
                        blocks.values().stream().map(DeferredBlock::get).toArray(Block[]::new))
                    .build(null));
    BRACE = registry.registerSimpleBlock("shaft_brace", LiftWorks.metal().lightLevel(s -> 7));
    items.registerSimpleBlockItem(BRACE);
    items.registerSimpleBlockItem(
        LandingGate.BLOCK =
            registry.registerBlock(
                "landing_gate", LandingGate::new, LiftWorks.metal().noOcclusion()));
    BILL = items.registerSimpleItem("waybill", new Item.Properties().stacksTo(1));
    items.register("ore_scanner", () -> new Scanner(new Item.Properties().stacksTo(1)));
    bus.addListener(Industry::caps);
  }

  private static void caps(RegisterCapabilitiesEvent e) {
    e.registerBlockEntity(
        Capabilities.ItemHandler.BLOCK,
        TYPE.get(),
        (be, face) -> be.kind == Kind.ROTARY_HEAD ? null : be.port);
  }

  static void say(Player p, String text) {
    p.displayClientMessage(Component.literal(text), true);
  }

  public static boolean ore(BlockState s) {
    if (s.is(Tags.Blocks.ORES) || s.is(Blocks.ANCIENT_DEBRIS) || s.is(Blocks.NETHER_QUARTZ_ORE))
      return true;
    for (int i = 0; i < 7; i++) if (s.is(Descent.ore(i))) return true;
    return false;
  }

  public static final class Scanner extends Item {
    Scanner(Properties p) {
      super(p);
    }

    public InteractionResultHolder<ItemStack> use(Level l, Player user, InteractionHand hand) {
      var stack = user.getItemInHand(hand);
      if (user instanceof ServerPlayer p && !p.getCooldowns().isOnCooldown(this)) {
        p.getCooldowns().addCooldown(this, 60);
        var at = p.blockPosition();
        BlockPos best = null;
        double dist = Double.MAX_VALUE;
        var cursor = new BlockPos.MutableBlockPos();
        for (int x = -8; x <= 8; x++)
          for (int z = -8; z <= 8; z++) {
            cursor.setWithOffset(at, x, 0, z);
            if (!l.hasChunkAt(cursor)) continue;
            var chunk = l.getChunkAt(cursor);
            for (int y = -10; y <= 6; y++) {
              int d = x * x + y * y + z * z;
              if (d >= dist) continue;
              cursor.setWithOffset(at, x, y, z);
              var state = chunk.getBlockState(cursor);
              if (!state.isAir() && ore(state)) {
                best = cursor.immutable();
                dist = d;
              }
            }
          }
        say(
            p,
            best == null
                ? "No ore nearby"
                : l.getBlockState(best).getBlock().getName().getString()
                    + "  •  "
                    + best.toShortString());
        if (best != null) Links.note(p, "scanned");
      }
      return InteractionResultHolder.sidedSuccess(stack, l.isClientSide);
    }
  }

  public static final class Machine extends Block implements EntityBlock {
    public final Kind kind;

    Machine(Properties p, Kind k) {
      super(p);
      kind = k;
      registerDefaultState(defaultBlockState().setValue(ON, false).setValue(FACE, Direction.NORTH));
    }

    @Override
    public MapCodec<Machine> codec() {
      return simpleCodec(p -> new Machine(p, kind));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
      b.add(ON, FACE);
    }

    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext c) {
      return defaultBlockState().setValue(FACE, c.getHorizontalDirection());
    }

    protected net.minecraft.world.phys.shapes.VoxelShape getShape(
        BlockState s,
        BlockGetter l,
        BlockPos p,
        net.minecraft.world.phys.shapes.CollisionContext c) {
      if (kind == Kind.CALL_BUTTON)
        return switch (s.getValue(FACE)) {
          case NORTH -> box(2, 0, 6, 14, 16, 16);
          case EAST -> box(0, 0, 2, 10, 16, 14);
          case SOUTH -> box(2, 0, 0, 14, 16, 10);
          default -> box(6, 0, 2, 16, 16, 14);
        };
      return kind == Kind.ROLLER_BELT ? box(0, 0, 0, 16, 7, 16) : super.getShape(s, l, p, c);
    }

    public BlockEntity newBlockEntity(BlockPos p, BlockState s) {
      return new Works(p, s);
    }

    public void setPlacedBy(
        Level l, BlockPos pos, BlockState s, LivingEntity entity, ItemStack stack) {
      if (entity instanceof ServerPlayer p && l.getBlockEntity(pos) instanceof Works w) w.claim(p);
    }

    protected void tick(BlockState s, ServerLevel l, BlockPos pos, RandomSource random) {
      if (l.getBlockEntity(pos) instanceof Works w) w.work(l);
    }

    protected void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moving) {
      if (!n.is(this)
          && l instanceof ServerLevel server
          && l.getBlockEntity(p) instanceof Works w) {
        w.retract(server);
        for (int i = 0; i < w.stock.getSlots(); i++)
          Containers.dropItemStack(
              l, p.getX() + .5, p.getY() + .5, p.getZ() + .5, w.stock.getStackInSlot(i));
        if (kind == Kind.WORKSHOP) Orders.remove(server, w);
      }
      super.onRemove(s, l, p, n, moving);
    }

    protected ItemInteractionResult useItemOn(
        ItemStack held,
        BlockState s,
        Level l,
        BlockPos pos,
        Player p,
        InteractionHand h,
        BlockHitResult hit) {
      if (kind == Kind.ROTARY_HEAD) return ItemInteractionResult.FAIL;
      if (held.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      if (p instanceof ServerPlayer user
          && l.getBlockEntity(pos) instanceof Works w
          && w.claim(user)) {
        if (Railway.offer(w, user, held)) return ItemInteractionResult.SUCCESS;
        if (kind == Kind.WORKSHOP && held.is(BILL.get())) Orders.bind(user, w, held);
        else {
          var rest = ItemHandlerHelper.insertItemStacked(w.port, held.copy(), false);
          if (!user.isCreative()) user.setItemInHand(h, rest);
          say(p, w.report());
        }
      }
      return ItemInteractionResult.sidedSuccess(l.isClientSide);
    }

    protected InteractionResult useWithoutItem(
        BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
      if (p instanceof ServerPlayer user
          && kind != Kind.ROTARY_HEAD
          && l.getBlockEntity(pos) instanceof Works w
          && w.claim(user)) {
        if (Railway.use(w, user)) return InteractionResult.SUCCESS;
        if (p.isShiftKeyDown()) {
          if (w.miner() && s.getValue(ON)) w.stop(user.serverLevel(), "Stopped");
          else {
            w.status = "Starting";
            w.wake(2);
            w.active(true);
          }
        } else {
          for (int i = w.first(); i < w.stock.getSlots(); i++)
            if (!w.stock.getStackInSlot(i).isEmpty()) {
              p.getInventory().placeItemBackInInventory(w.stock.extractItem(i, 64, false));
              break;
            }
        }
        say(user, w.report());
      }
      return InteractionResult.sidedSuccess(l.isClientSide);
    }
  }

  public static final class Works extends BlockEntity {
    public final Kind kind;
    UUID owner;
    BlockPos town, route;
    int depth, heat;
    String status = "Ready";
    private boolean internal;
    final ItemStackHandler stock;
    int profile;
    boolean received;
    Transit cutter;
    public final IItemHandler port;

    Works(BlockPos pos, BlockState s) {
      super(TYPE.get(), pos, s);
      kind = ((Machine) s.getBlock()).kind;
      stock =
          new ItemStackHandler(
              kind == Kind.ROLLER_BELT
                  ? 1
                  : kind == Kind.ROTARY_HEAD
                      ? 0
                      : kind == Kind.WORKSHOP
                          ? 6
                          : kind == Kind.WAREHOUSE || kind == Kind.FREIGHT_PLATFORM ? 9 : 30) {
            protected void onContentsChanged(int slot) {
              setChanged();
              if (!internal
                  && !isRemoved()
                  && !miner()
                  && kind != Kind.WAREHOUSE
                  && kind != Kind.FREIGHT_PLATFORM) wake(6);
            }
          };
      port =
          new IItemHandler() {
            public int getSlots() {
              return stock.getSlots();
            }

            public ItemStack getStackInSlot(int slot) {
              return stock.getStackInSlot(slot);
            }

            public int getSlotLimit(int slot) {
              return 64;
            }

            public boolean isItemValid(int slot, ItemStack s) {
              if (kind == Kind.ROLLER_BELT
                  || kind == Kind.WAREHOUSE
                  || kind == Kind.FREIGHT_PLATFORM) return true;
              if (Railway.special(kind)) return Railway.accepts(kind, slot, s);
              return switch (slot) {
                case 0 ->
                    (kind != Kind.TUNNEL_BORER || !IndustryMod.CREATE)
                        && (s.is(Items.COAL) || s.is(Items.CHARCOAL));
                case 1 ->
                    kind == Kind.TUNNEL_BORER
                        ? s.is(BRACE.get().asItem())
                        : kind == Kind.WORKSHOP && ingot(s) != null;
                case 2 ->
                    kind == Kind.TUNNEL_BORER
                        ? s.is(IndustryMod.STATION.get().asItem())
                        : kind == Kind.WORKSHOP && s.is(Items.IRON_INGOT);
                default -> false;
              };
            }

            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
              if (!isItemValid(slot, stack)) return stack;
              var rest = stock.insertItem(slot, stack, simulate);
              if (!simulate && kind == Kind.WAREHOUSE && rest.getCount() < stack.getCount())
                received = false;
              return rest;
            }

            public ItemStack extractItem(int slot, int count, boolean simulate) {
              return slot >= first() ? stock.extractItem(slot, count, simulate) : ItemStack.EMPTY;
            }
          };
    }

    public void onLoad() {
      super.onLoad();
      if (kind == Kind.DEPOT
          || kind == Kind.BUILDERS_YARD
          || kind == Kind.RAIL_SWITCH
          || kind == Kind.RAIL_SIGNAL
          || Railway.processor(kind)) wake(40);
      if (kind == Kind.WORKSHOP
          || kind == Kind.ROLLER_BELT && !stock.getStackInSlot(0).isEmpty()
          || miner() && getBlockState().getValue(ON)) wake(20);
    }

    boolean miner() {
      return kind == Kind.DRILL_RIG || kind == Kind.TUNNEL_BORER || Railway.borer(kind);
    }

    int first() {
      return kind == Kind.ROLLER_BELT || kind == Kind.WAREHOUSE || kind == Kind.FREIGHT_PLATFORM
          ? 0
          : Railway.borer(kind) ? 4 : 3;
    }

    boolean claim(ServerPlayer p) {
      if (kind == Kind.DEPOT
          || kind == Kind.RAIL_SIGNAL
          || kind == Kind.RAIL_SWITCH
          || kind == Kind.CALL_BUTTON
          || kind == Kind.WAREHOUSE
          || kind == Kind.FREIGHT_PLATFORM
          || kind == Kind.BUILDERS_YARD)
        return !p.isSpectator() && p.serverLevel().mayInteract(p, worldPosition);
      if (!p.mayBuild() || p.isSpectator() || !p.serverLevel().mayInteract(p, worldPosition))
        return false;
      if (owner != null && !owner.equals(p.getUUID())) {
        say(p, "Owned by another miner");
        return false;
      }

      if (owner == null) {
        owner = p.getUUID();
        setChanged();
        if (kind == Kind.WORKSHOP) {
          town = Links.settlement(p.serverLevel(), worldPosition);
          if (town == null && !net.neoforged.fml.ModList.get().isLoaded("descent_inhabitants"))
            town = worldPosition;
          Links.note(p, "workshop");
        }
      }
      return true;
    }

    String report() {
      if (Railway.borer(kind)) return Railway.report(this);
      return status
          + "  |  "
          + (miner() ? "Y " + (worldPosition.getY() - depth) + "  " : "")
          + (kind == Kind.ROLLER_BELT || kind == Kind.TUNNEL_BORER && IndustryMod.CREATE
              ? ""
              : "Coal " + stock.getStackInSlot(0).getCount())
          + (kind == Kind.TUNNEL_BORER
              ? "  Braces "
                  + stock.getStackInSlot(1).getCount()
                  + "  Stops "
                  + stock.getStackInSlot(2).getCount()
              : route != null ? "  → " + route.toShortString() : "");
    }

    void wake(int ticks) {
      if (level instanceof ServerLevel l && !isRemoved())
        l.scheduleTick(worldPosition, getBlockState().getBlock(), ticks);
    }

    void active(boolean yes) {
      var s = getBlockState();
      if (level != null && !isRemoved() && s.getValue(ON) != yes)
        level.setBlock(worldPosition, s.setValue(ON, yes), 2);
    }

    float speed(ServerLevel l) {
      float rpm =
          l.getBlockEntity(worldPosition.above()) instanceof LiftWorks.Drive top
              ? Math.abs(top.rpm())
              : -1;
      if (kind == Kind.TUNNEL_BORER || Railway.borer(kind)) return rpm;
      for (Direction d : Direction.Plane.HORIZONTAL) {
        var b = worldPosition.relative(d);
        if (l.hasChunkAt(b) && l.getBlockEntity(b) instanceof LiftWorks.Drive drive)
          rpm = Math.max(rpm, Math.abs(drive.rpm()));
      }
      return rpm;
    }

    void retract(ServerLevel l) {
      if (cutter != null) {
        cutter.discard();
        cutter = null;
      }
      if (!miner() || depth == 0 || Railway.borer(kind)) return;
      var head = worldPosition.below(depth);
      if (l.getBlockState(head).is(block(Kind.ROTARY_HEAD))
          && l.getBlockEntity(head) instanceof Works w
          && worldPosition.equals(w.route)) l.removeBlock(head, false);
    }

    void stop(ServerLevel l, String message) {
      status = message;
      retract(l);
      active(false);
      setChanged();
      if (owner != null && l.getPlayerByUUID(owner) instanceof ServerPlayer p) say(p, report());
    }

    static Item ingot(ItemStack in) {
      return in.is(Items.RAW_IRON)
          ? Items.IRON_INGOT
          : in.is(Items.RAW_GOLD)
              ? Items.GOLD_INGOT
              : in.is(Items.RAW_COPPER) ? Items.COPPER_INGOT : null;
    }

    void work(ServerLevel l) {
      internal = true;
      try {
        if (Railway.special(kind) && !Railway.borer(kind)) {
          Railway.tick(l, this);
          return;
        }
        if (kind == Kind.ROLLER_BELT) {
          belt(l);
          return;
        }
        if (kind == Kind.WORKSHOP) {
          smelt(l);
          return;
        }
        if (!miner() || !getBlockState().getValue(ON)) return;
        var ownerPlayer = owner == null ? null : l.getPlayerByUUID(owner);
        if (!(ownerPlayer instanceof ServerPlayer p) || !p.mayBuild() || p.isSpectator()) {
          stop(l, "Owner away");
          return;
        }
        if (l.hasNeighborSignal(worldPosition)) {
          stop(l, "Safety stop");
          return;
        }
        float rpm = speed(l);
        if (rpm == 0
            || (kind == Kind.TUNNEL_BORER || Railway.borer(kind))
                && IndustryMod.CREATE
                && rpm < 1) {
          stop(l, "Power a Crown Drive on top");
          return;
        }
        if (rpm < 0 && heat == 0 && stock.getStackInSlot(0).isEmpty()) {
          stop(l, "Load coal");
          return;
        }
        var failure = Railway.borer(kind) ? Railway.cut(l, p, this) : cut(l, p);
        if (failure != null) {
          stop(l, failure);
          return;
        }
        if (rpm < 0) {
          if (heat == 0) {
            stock.extractItem(0, 1, false);
            heat = kind == Kind.TUNNEL_BORER || Railway.borer(kind) ? 2 : 12;
          }
          heat--;
        }
        status = Railway.borer(kind) ? "Advancing" : "Drilling";
        setChanged();
        int delay = rpm < 0 ? 30 : Math.clamp(Math.round(480 / rpm), 6, 60);
        if (Railway.borer(kind))
          delay = Math.max(6, delay / (stock.getStackInSlot(3).isEmpty() ? 1 : 2));
        if (kind == Kind.HORIZONTAL_BORER) Transit.cut(l, this, delay);
        wake(delay);
      } finally {
        internal = false;
      }
    }

    private void belt(ServerLevel l) {
      var cargo = stock.getStackInSlot(0);
      if (cargo.isEmpty()) {
        active(false);
        return;
      }
      var dir = getBlockState().getValue(FACE);
      var target = worldPosition.relative(dir);
      if (l.hasChunkAt(target)) {
        var sink = l.getCapability(Capabilities.ItemHandler.BLOCK, target, dir.getOpposite());
        if (sink != null) {
          var rest = ItemHandlerHelper.insertItemStacked(sink, cargo.copy(), false);
          if (rest.getCount() < cargo.getCount()) {
            stock.setStackInSlot(0, rest);
            status = "Delivered";
            active(true);
            wake(6);
            return;
          }
        }
      }
      status = "Output blocked";
      active(false);
      wake(40);
    }

    private void smelt(ServerLevel l) {
      boolean more = Orders.service(l, this, stock);
      var in = stock.getStackInSlot(1);
      Item result = ingot(in);
      float rpm = result == null ? -1 : speed(l);
      boolean run =
          result != null
              && rpm != 0
              && (rpm > 0 || heat > 0 || !stock.getStackInSlot(0).isEmpty())
              && stock.insertItem(3, new ItemStack(result), true).isEmpty();
      if (run) {
        if (rpm < 0) {
          if (heat == 0) {
            stock.extractItem(0, 1, false);
            heat = 8;
          }
          heat--;
        }
        stock.extractItem(1, 1, false);
        stock.insertItem(3, new ItemStack(result), false);
        status = "Smelting";
        setChanged();
      } else if (!more) status = "Idle";
      active(run);
      if (run || more) wake(run ? rpm > 0 ? 20 : 80 : 100);
    }

    private String cut(ServerLevel l, ServerPlayer p) {
      boolean big = kind == Kind.TUNNEL_BORER;
      int r = big ? 2 : 0, next = depth + 1;
      var at = worldPosition.below(next);
      if (at.getY() <= l.getMinBuildHeight() + 1) return "Floor";
      boolean landing = big && next % 16 == 4, brace = big && next % 4 == 0;
      if (brace && stock.getStackInSlot(1).getCount() < 4) return "Load four braces";
      if (landing && stock.getStackInSlot(2).getCount() < 3) return "Load three Lift Stations";
      var zone = new AABB(at).inflate(r, 0, r);
      if (!l.getEntitiesOfClass(
              LivingEntity.class, zone.inflate(0, 1, 0), e -> e.isAlive() && !e.isSpectator())
          .isEmpty()) return "Shaft occupied";
      var changes = new LinkedHashMap<BlockPos, BlockState>();
      var tool = new ItemStack(Items.DIAMOND_PICKAXE);
      for (int x = -r - 1; x <= r + 1; x++)
        for (int z = -r - 1; z <= r + 1; z++) {
          var b = at.offset(x, 0, z);
          if (!l.hasChunkAt(b) || !l.getWorldBorder().isWithinBounds(b))
            return "Edge of loaded area";
          if (!l.getFluidState(b).isEmpty()) return "Fluid near cutter";
          if (Math.max(Math.abs(x), Math.abs(z)) > r) continue;
          if (!l.getFluidState(b.above()).isEmpty()
              || !l.getFluidState(b.below()).isEmpty()
              || l.getBlockState(b.above()).getBlock() instanceof FallingBlock)
            return "Unstable roof or fluid";
          var s = l.getBlockState(b);
          if (!l.mayInteract(p, b)) return "Protected";
          if (s.isAir()) continue;
          if (s.hasBlockEntity()
              || s.getDestroySpeed(l, b) < 0
              || !rock(s)
              || s.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(s))
            return "Obstacle " + b.toShortString();
          if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(l, b, s, p)).isCanceled())
            return "Protected";
          changes.put(b, s);
        }
      // Reserve every drop before changing the first block. Commit only this loot roll.
      var drops = new ArrayList<ItemStack>();
      for (var e : changes.entrySet())
        drops.addAll(Block.getDrops(e.getValue(), l, e.getKey(), null, p, tool));
      var planned = new ItemStackHandler(stock.getSlots() - 3);
      for (int i = 3; i < stock.getSlots(); i++)
        planned.setStackInSlot(i - 3, stock.getStackInSlot(i).copy());
      for (var s : drops)
        if (!ItemHandlerHelper.insertItemStacked(planned, s, false).isEmpty()) return "Output full";
      // A break handler may have changed even an empty position during validation.
      for (int x = -r; x <= r; x++)
        for (int z = -r; z <= r; z++) {
          var cell = at.offset(x, 0, z);
          var expected = changes.get(cell);
          if (expected == null ? !l.isEmptyBlock(cell) : l.getBlockState(cell) != expected)
            return "Terrain changed";
        }
      retract(l);
      for (var b : changes.keySet())
        l.setBlock(
            b, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
      for (int i = 3; i < stock.getSlots(); i++)
        stock.setStackInSlot(i, planned.getStackInSlot(i - 3));
      if (brace) {
        for (int x : new int[] {-2, 2})
          for (int z : new int[] {-2, 2})
            l.setBlock(at.offset(x, 0, z), BRACE.get().defaultBlockState(), 3);
        stock.extractItem(1, 4, false);
      }
      if (landing) {
        for (int x = -1; x <= 1; x++)
          l.setBlock(
              at.offset(x, 0, 1),
              IndustryMod.STATION
                  .get()
                  .defaultBlockState()
                  .setValue(LiftStation.FACING, Direction.NORTH),
              3);
        stock.extractItem(2, 3, false);
      }
      depth = next;
      l.setBlock(at, block(Kind.ROTARY_HEAD).defaultBlockState().setValue(ON, big), 3);
      if (l.getBlockEntity(at) instanceof Works head) {
        head.route = worldPosition;
        head.setChanged();
      }
      Links.note(p, big ? "bored" : "drilled");
      return null;
    }

    boolean rock(BlockState s) {
      return ore(s)
          || s.is(Tags.Blocks.STONES)
          || s.is(BlockTags.BASE_STONE_OVERWORLD)
          || s.is(BlockTags.BASE_STONE_NETHER)
          || s.is(BlockTags.DIRT)
          || s.is(Blocks.GRAVEL)
          || s.is(Blocks.SAND)
          || s.is(Blocks.CALCITE)
          || s.is(Blocks.DRIPSTONE_BLOCK)
          || s.is(Blocks.AMETHYST_BLOCK)
          || s.is(Blocks.CLAY)
          || s.is(Blocks.ICE)
          || s.is(Blocks.PACKED_ICE)
          || s.is(Blocks.BLUE_ICE)
          || s.is(Blocks.SOUL_SAND)
          || s.is(Blocks.SOUL_SOIL);
    }

    protected void saveAdditional(CompoundTag t, HolderLookup.Provider lookup) {
      super.saveAdditional(t, lookup);
      t.put("Stock", stock.serializeNBT(lookup));
      if (owner != null) t.putUUID("Owner", owner);
      if (town != null) t.putLong("Town", town.asLong());
      if (route != null) t.putLong("Route", route.asLong());
      t.putInt("Depth", depth);
      t.putInt("Profile", profile);
      t.putBoolean("Received", received);
      t.putInt("Heat", heat);
      t.putString("Status", status);
    }

    protected void loadAdditional(CompoundTag t, HolderLookup.Provider lookup) {
      super.loadAdditional(t, lookup);
      stock.deserializeNBT(lookup, t.getCompound("Stock"));
      owner = t.hasUUID("Owner") ? t.getUUID("Owner") : null;
      town = t.contains("Town") ? BlockPos.of(t.getLong("Town")) : null;
      route = t.contains("Route") ? BlockPos.of(t.getLong("Route")) : null;
      received = t.getBoolean("Received");
      depth = t.getInt("Depth");
      profile = Math.clamp(t.getInt("Profile"), 0, 2);
      heat = t.getInt("Heat");
      status = t.getString("Status");
    }
  }

  private Industry() {}
}
