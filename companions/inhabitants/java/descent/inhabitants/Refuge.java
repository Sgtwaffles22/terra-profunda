package descent.inhabitants;

import static net.minecraft.world.level.block.Blocks.*;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import descent.*;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

/** One compact hall per start, with its own saved variant and native structure placement. */
public final class Refuge extends Structure implements descent.api.Landmark {
  public boolean carve() {
    return true;
  }

  private static final MapCodec<Refuge> CODEC =
      RecordCodecBuilder.mapCodec(
          i ->
              i.group(
                      settingsCodec(i),
                      Codec.BOOL.fieldOf("inhabited").forGetter((Refuge r) -> r.inhabited))
                  .apply(i, Refuge::new));
  private static final DeferredRegister<StructureType<?>> TYPES =
      DeferredRegister.create(Registries.STRUCTURE_TYPE, "descent");
  private static final DeferredRegister<StructurePieceType> PARTS =
      DeferredRegister.create(Registries.STRUCTURE_PIECE, "descent");
  private static final DeferredHolder<StructureType<?>, StructureType<Refuge>> TYPE =
      TYPES.register("refuge", () -> () -> CODEC);
  private static final DeferredHolder<StructurePieceType, StructurePieceType> HALL =
      PARTS.register("hall", () -> (StructurePieceType.ContextlessType) Hall::new);

  static void register(IEventBus bus) {
    TYPES.register(bus);
    PARTS.register(bus);
  }

  private final boolean inhabited;

  private Refuge(StructureSettings config, boolean inhabited) {
    super(config);
    this.inhabited = inhabited;
  }

  public StructureType<?> type() {
    return TYPE.get();
  }

  protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
    if (!(ctx.biomeSource() instanceof Strata)
        || !descent.Depth.supported(ctx.heightAccessor().getMinBuildHeight()))
      return Optional.empty();
    int y = inhabited ? -132 - ctx.random().nextInt(320) : -565 - ctx.random().nextInt(299);
    var center = ctx.chunkPos().getMiddleBlockPosition(y);
    if (((Strata) ctx.biomeSource()).hadal
        && HadalOcean.overlaps(
            ctx.randomState().sampler(),
            center.getX() - 7,
            center.getZ() - 7,
            center.getX() + 7,
            center.getZ() + 7,
            y + 7,
            (Strata) ctx.biomeSource())) return Optional.empty();
    return Optional.of(new GenerationStub(center, b -> b.addPiece(new Hall(center, inhabited))));
  }

  private static final class Hall extends StructurePiece {
    final boolean town;

    Hall(BlockPos center, boolean town) {
      super(
          HALL.get(),
          0,
          BoundingBox.fromCorners(center.offset(-7, -2, -7), center.offset(7, 7, 7)));
      setOrientation(Direction.SOUTH);
      this.town = town;
    }

    Hall(CompoundTag tag) {
      super(HALL.get(), tag);
      town = tag.getBoolean("Town");
    }

    protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
      tag.putBoolean("Town", town);
    }

    public void postProcess(
        WorldGenLevel level,
        StructureManager manager,
        ChunkGenerator generator,
        RandomSource rng,
        BoundingBox area,
        ChunkPos cp,
        BlockPos start) {
      generateAirBox(level, area, 0, 3, 0, 14, 9, 14);
      for (int x = 0; x <= 14; x++)
        for (int z = 0; z <= 14; z++) {
          boolean wall = x == 0 || z == 0 || x == 14 || z == 14;
          boolean aisle = Math.abs(x - 7) <= 1 || Math.abs(z - 7) <= 1;
          boolean beam = (x == 2 || x == 12) && (z == 2 || z == 12 || z == 7);
          for (int h = 0; h <= 2; h++) {
            Block b =
                h < 2
                    ? COBBLED_DEEPSLATE
                    : aisle
                        ? POLISHED_ANDESITE
                        : town
                            ? SPRUCE_PLANKS
                            : rng.nextBoolean() ? MOSSY_STONE_BRICKS : CRACKED_STONE_BRICKS;
            placeBlock(level, b.defaultBlockState(), x, h, z, area);
          }
          if (beam || wall && !aisle) {
            int high = town ? 8 : 3 + rng.nextInt(beam ? 6 : 3);
            for (int h = 3; h <= high; h++) {
              Block b =
                  beam
                      ? (h == 6 ? SHROOMLIGHT : STRIPPED_DARK_OAK_LOG)
                      : town && h == 5 ? TINTED_GLASS : DEEPSLATE_BRICKS;
              placeBlock(level, b.defaultBlockState(), x, h, z, area);
            }
          }
          if (town || beam)
            placeBlock(
                level, (aisle ? CUT_COPPER : DEEPSLATE_TILES).defaultBlockState(), x, 9, z, area);
          if (town && (x == 2 || x == 12))
            placeBlock(level, DARK_OAK_LOG.defaultBlockState(), x, 8, z, area);
        }
      if (town) {
        for (int x : new int[] {4, 10}) {
          var bed = CYAN_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
          placeBlock(level, bed, x, 3, 10, area);
          placeBlock(level, bed.setValue(BedBlock.PART, BedPart.HEAD), x, 3, 11, area);
          placeBlock(
              level, (x == 4 ? STONECUTTER : SMITHING_TABLE).defaultBlockState(), x, 3, 3, area);
          placeBlock(level, LANTERN.defaultBlockState(), x, 3, 7, area);
          var pos = getWorldPos(x, 3, 5);
          if (area.isInside(pos)) {
            var miner = new Villager(EntityType.VILLAGER, level.getLevel(), VillagerType.TAIGA);
            miner.moveTo(pos, .0f, 0f);
            miner.setPersistenceRequired();
            miner.setVillagerData(
                miner
                    .getVillagerData()
                    .setProfession(
                        x == 4 ? VillagerProfession.MASON : VillagerProfession.TOOLSMITH));
            level.addFreshEntityWithPassengers(miner);
          }
        }
        placeBlock(level, CRAFTING_TABLE.defaultBlockState(), 1, 3, 5, area);
        placeBlock(level, BLAST_FURNACE.defaultBlockState(), 1, 3, 6, area);
      } else {
        for (int i = 3; i <= 11; i++) {
          placeBlock(level, RAIL.defaultBlockState(), 7, 3, i, area);
          if (rng.nextBoolean()) placeBlock(level, COBWEB.defaultBlockState(), i, 3, 12, area);
        }
        for (int i : new int[] {4, 10})
          placeBlock(level, SOUL_LANTERN.defaultBlockState(), i, 3, 4, area);
      }
      createChest(
          level,
          area,
          rng,
          11,
          3,
          5,
          town ? BuiltInLootTables.VILLAGE_TOOLSMITH : BuiltInLootTables.ABANDONED_MINESHAFT);
    }
  }
}
