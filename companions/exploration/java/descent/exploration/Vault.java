package descent.exploration;

import static net.minecraft.world.level.block.Blocks.*;

import com.mojang.serialization.MapCodec;
import descent.*;
import descent.api.Links;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class Vault extends Structure implements descent.api.Landmark {
  public static final int ENTRY = -1936, FLOOR = -1986;
  private static final MapCodec<Vault> CODEC = simpleCodec(Vault::new);
  private static final DeferredRegister<StructureType<?>> TYPES =
      DeferredRegister.create(Registries.STRUCTURE_TYPE, "descent");
  private static final DeferredRegister<StructurePieceType> PARTS =
      DeferredRegister.create(Registries.STRUCTURE_PIECE, "descent");
  private static final DeferredHolder<StructureType<?>, StructureType<Vault>> TYPE =
      TYPES.register("abyss_vault", () -> () -> CODEC);
  private static final DeferredHolder<StructurePieceType, StructurePieceType> ROOM =
      PARTS.register("reliquary", () -> (StructurePieceType.ContextlessType) Room::new);
  public static DeferredBlock<Seal> SEAL;
  public static DeferredItem<Heart> HEART, RESONANT;

  public BlockPos anchor(BoundingBox box) {
    return box.getCenter().atY(ENTRY).south(4);
  }

  public static final int LANDING = -2022;

  static void register(
      IEventBus bus, DeferredRegister.Blocks blocks, DeferredRegister.Items items) {
    RESONANT =
        items.register(
            "resonant_heart",
            () -> new Heart(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
    TYPES.register(bus);
    PARTS.register(bus);
    SEAL =
        blocks.registerBlock(
            "abyss_seal",
            Seal::new,
            BlockBehaviour.Properties.ofFullCopy(OBSIDIAN)
                .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                .lightLevel(s -> s.getValue(Seal.MARK) == 4 ? 3 : 11));
    items.registerSimpleBlockItem(SEAL);
    HEART =
        items.register(
            "abyss_heart",
            () -> new Heart(new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.EPIC)));
  }

  Vault(StructureSettings settings) {
    super(settings);
  }

  public StructureType<?> type() {
    return TYPE.get();
  }

  protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
    if (!(ctx.biomeSource() instanceof Strata)
        || !descent.Depth.supported(ctx.heightAccessor().getMinBuildHeight()))
      return Optional.empty();
    var center = ctx.chunkPos().getMiddleBlockPosition(FLOOR);
    return Optional.of(
        new GenerationStub(
            center,
            b ->
                b.addPiece(
                    new Room(center, ctx.heightAccessor().getMinBuildHeight() == Depth.BEYOND))));
  }

  public static final class Heart extends Item {
    Heart(Properties p) {
      super(p);
    }

    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
      var stack = p.getItemInHand(h);
      if (!(descent.api.NetherRegion.underground(l, p.blockPosition())
              || (Depth.separate(l) && p.getBlockY() <= Depth.HADAL_TOP))
          || p.getCooldowns().isOnCooldown(this)) {
        if (!l.isClientSide)
          p.displayClientMessage(
              Component.translatable(
                  Depth.separate(l) ? "descent.heart.separate" : "descent.heart.sleep"),
              true);
        return InteractionResultHolder.fail(stack);
      }
      if (!l.isClientSide) {
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 900));
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 900));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 300));
        boolean upgraded = this == RESONANT.get();
        if (upgraded) p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 900, 1));
        int delay = upgraded ? 1200 : 1800;
        p.getCooldowns().addCooldown(HEART.get(), delay);
        p.getCooldowns().addCooldown(RESONANT.get(), delay);
        l.playSound(
            null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, .6f, .8f);
      }
      return InteractionResultHolder.sidedSuccess(stack, l.isClientSide);
    }
  }

  // Marks 0..3 count successful tones at the center. 4 is inert. 5..7 are the outer keys.
  public static final class Seal extends Block {
    public static final IntegerProperty MARK = IntegerProperty.create("mark", 0, 7);

    Seal(Properties p) {
      super(p);
      registerDefaultState(defaultBlockState().setValue(MARK, 4));
    }

    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
      b.add(MARK);
    }

    protected InteractionResult useWithoutItem(
        BlockState s, Level l, BlockPos pos, Player p, BlockHitResult hit) {
      if (l.isClientSide) return InteractionResult.SUCCESS;
      int mark = s.getValue(MARK);
      var center =
          switch (mark) {
            case 5 -> pos.east(4);
            case 6 -> pos.south(4);
            case 7 -> pos.west(4);
            default -> pos;
          };
      if (!l.hasChunkAt(center)) return InteractionResult.PASS;
      var core = l.getBlockState(center);
      if (!core.is(this) || core.getValue(MARK) >= 4) {
        p.displayClientMessage(Component.translatable("descent.seal.empty"), true);
        return InteractionResult.CONSUME;
      }
      int step = core.getValue(MARK);
      if (mark <= 3 && step == 3) {
        l.setBlock(center, core.setValue(MARK, 4), 3);
        var gift = new ItemStack(HEART.get());
        if (!p.addItem(gift)) p.drop(gift, false);
        l.playSound(null, center, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1, 1.4f);
        if (p instanceof net.minecraft.server.level.ServerPlayer reader)
          Links.note(reader, "heart");
        p.displayClientMessage(Component.translatable("descent.seal.open"), true);
      } else if (mark >= 5 && step < 3) {
        int progress = mark == step + 5 ? step + 1 : 0;
        l.setBlock(center, core.setValue(MARK, progress), 3);
        l.playSound(
            null,
            pos,
            SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.BLOCKS,
            1,
            .55f + progress * .4f);
        p.displayClientMessage(
            Component.translatable(
                progress == 0 ? "descent.seal.reset" : "descent.seal.progress", progress),
            true);
      } else p.displayClientMessage(Component.translatable("descent.seal.hint"), true);
      return InteractionResult.CONSUME;
    }
  }

  private static final class Room extends StructurePiece {
    Room(BlockPos c, boolean expanded) {
      super(
          ROOM.get(),
          0,
          BoundingBox.fromCorners(
              c.offset(-7, expanded ? LANDING - FLOOR - 1 : -2, -7),
              c.offset(7, ENTRY - FLOOR + 4, 7)));
      setOrientation(Direction.SOUTH);
    }

    Room(CompoundTag tag) {
      super(ROOM.get(), tag);
    }

    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {}

    public void postProcess(
        WorldGenLevel l,
        StructureManager manager,
        ChunkGenerator generator,
        RandomSource rng,
        BoundingBox area,
        ChunkPos cp,
        BlockPos start) {
      int top = ENTRY - FLOOR;
      int base = FLOOR - getBoundingBox().minY();
      if (base > 2) {
        // Open the lower station onto a three-wide path through the surrounding reef.
        for (int x = -6; x <= 6; x++)
          for (int z = -6; z <= 6; z++) {
            if (Math.abs(x) > 1 && Math.abs(z) > 1 && Math.max(Math.abs(x), Math.abs(z)) > 3)
              continue;
            for (int y = 0; y <= 5; y++) {
              Block b =
                  y == 0
                      ? BLACKSTONE
                      : y == 1
                          ? (Math.abs(x) == 3 && Math.abs(z) == 3
                              ? Descent.PRISM.get()
                              : POLISHED_BLACKSTONE_BRICKS)
                          : AIR;
              placeBlock(l, b.defaultBlockState(), x + 7, y, z + 7, area);
            }
          }
        for (int y = 1; y <= base; y++)
          for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
              boolean car = dx == 0 && dz == 0;
              Block b =
                  car
                      ? AIR
                      : y == 1
                          ? POLISHED_BLACKSTONE_BRICKS
                          : y < 6 ? AIR : y % 7 == 0 ? Descent.PRISM.get() : GLASS;
              placeBlock(l, b.defaultBlockState(), 7 + dx, y, 10 + dz, area);
            }
      }
      for (int x = -7; x <= 7; x++)
        for (int z = -7; z <= 7; z++) {
          int r = Math.max(Math.abs(x), Math.abs(z));
          for (int y = -2; y <= 8; y++) {
            boolean pillar = Math.abs(x) == 5 && Math.abs(z) == 5;
            Block block =
                y < 0
                    ? BLACKSTONE
                    : y == 0
                        ? (r == 4 || r == 2 ? CHISELED_POLISHED_BLACKSTONE : POLISHED_BLACKSTONE)
                        : y == 8 || r == 7
                            ? POLISHED_BLACKSTONE_BRICKS
                            : pillar
                                ? (y == 4 ? SEA_LANTERN : CRYING_OBSIDIAN)
                                : y == 7 && (r == 6 || r == 2) ? GILDED_BLACKSTONE : AIR;
            if (base > 2 && x == 0 && z == 3 && y <= 0) continue;
            placeBlock(l, block.defaultBlockState(), x + 7, y + base, z + 7, area);
          }
        }
      // The car moves in the column NORTH of the station. Leave it clear even at stops.
      for (int y = 1; y <= top + 4; y++)
        for (int dx = -2; dx <= 2; dx++)
          for (int dz = -2; dz <= 2; dz++) {
            int r = Math.max(Math.abs(dx), Math.abs(dz));
            boolean lobby = y >= top - 1;
            if (!lobby && r > 1 || y <= 6 && r != 0) continue;
            Block block =
                lobby
                    ? (r == 2 || y == top + 4 || y == top - 1 ? POLISHED_BLACKSTONE_BRICKS : AIR)
                    : r == 1 ? (y % 6 == 0 ? SEA_LANTERN : GLASS) : AIR;
            if (r == 0) block = y == top + 4 ? SEA_LANTERN : AIR;
            placeBlock(l, block.defaultBlockState(), 7 + dx, y + base, 10 + dz, area);
          }
      // Facing is in world coordinates, independent of the piece's serialization mirror.
      var lane = getBoundingBox().getCenter().south(4);
      if (Links.transport != null) {
        var stop =
            Links.block("lift_station")
                .defaultBlockState()
                .setValue(LadderBlock.FACING, Direction.NORTH);
        for (int y :
            base > 2
                ? new int[] {LANDING, FLOOR + 1, ENTRY - 1}
                : new int[] {FLOOR + 1, ENTRY - 1}) {
          var pos = lane.atY(y);
          if (area.isInside(pos)) l.setBlock(pos, stop, 2);
        }
      } else {
        for (int y = base > 2 ? LANDING : FLOOR + 1; y <= ENTRY; y++) {
          var pos = lane.atY(y);
          if (area.isInside(pos)) l.setBlock(pos, GLASS.defaultBlockState(), 2);
          if (area.isInside(pos.north()))
            l.setBlock(
                pos.north(),
                LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH),
                2);
        }
      }
      int[][] marks = {{0, 0, 0}, {-4, 0, 5}, {0, -4, 6}, {4, 0, 7}};
      for (var m : marks)
        placeBlock(
            l,
            SEAL.get().defaultBlockState().setValue(Seal.MARK, m[2]),
            7 + m[0],
            base + 1,
            7 + m[1],
            area);
    }
  }
}
