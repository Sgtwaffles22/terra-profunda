package descent.inhabitants;

import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class Settlement extends Structure implements descent.api.Landmark {
  public static final List<String> NAMES =
      List.of(
          "miners_outpost",
          "crystal_haven",
          "ironforge_city",
          "frosthold",
          "ember_citadel",
          "forgotten_capital");
  static final int[] TOP = {-100, -350, -600, -800, -1100, -1700};
  static final int[] BOTTOM = {-350, -600, -800, -950, -1500, -1950};
  private static final MapCodec<Settlement> CODEC =
      RecordCodecBuilder.mapCodec(
          i ->
              i.group(
                      settingsCodec(i),
                      Codec.intRange(0, 5).fieldOf("district").forGetter((Settlement s) -> s.index))
                  .apply(i, Settlement::new));
  private static final DeferredRegister<StructureType<?>> TYPES =
      DeferredRegister.create(Registries.STRUCTURE_TYPE, "descent");
  private static final DeferredRegister<StructurePieceType> PARTS =
      DeferredRegister.create(Registries.STRUCTURE_PIECE, "descent");
  private static final DeferredHolder<StructureType<?>, StructureType<Settlement>> TYPE =
      TYPES.register("settlement", () -> () -> CODEC);
  private static final DeferredHolder<StructurePieceType, StructurePieceType> COURT =
      PARTS.register("market", () -> (StructurePieceType.ContextlessType) Market::new);

  static void register(IEventBus bus) {
    TYPES.register(bus);
    PARTS.register(bus);
  }

  private final int index;

  public int district() {
    return index;
  }

  private Settlement(StructureSettings config, int i) {
    super(config);
    index = i;
  }

  @Override
  public StructureType<?> type() {
    return TYPE.get();
  }

  @Override
  protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
    if (!(ctx.biomeSource() instanceof Strata source)) return Optional.empty();
    int y = TOP[index] - 18 - ctx.random().nextInt(TOP[index] - BOTTOM[index] - 36);
    if (source.hadal && index >= 4) y = (index == 4 ? -1804 : -1908) - ctx.random().nextInt(19);
    var origin = ctx.chunkPos().getMiddleBlockPosition(y);
    if (source.hadal && index < 4) {
      int dx = Links.transport != null ? 80 : 18, dz = Links.transport != null ? 24 : 18;
      if (HadalOcean.overlaps(
          ctx.randomState().sampler(),
          origin.getX() - dx,
          origin.getZ() - dz,
          origin.getX() + dx,
          origin.getZ() + dz,
          y + 14,
          source)) return Optional.empty();
    }
    return Optional.of(new GenerationStub(origin, b -> b.addPiece(new Market(origin, index))));
  }

  public static BlockPos locate(ServerLevel l, BlockPos from, int index) {
    if (!Gates.active(l) || !l.structureManager().shouldGenerateStructures()) return null;
    var key =
        ResourceKey.create(
            Registries.STRUCTURE,
            ResourceLocation.parse("descent:" + (index == 6 ? "abyss_vault" : NAMES.get(index))));
    var h = l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null);
    if (h == null) return null;
    var match =
        l.getChunkSource()
            .getGenerator()
            .findNearestMapStructure(l, HolderSet.direct(h), from, 6, false);
    if (match == null) return null;
    var cp = new ChunkPos(match.getFirst());
    var start =
        l.getChunk(cp.x, cp.z, ChunkStatus.STRUCTURE_STARTS, true).getStartForStructure(h.value());
    if (start == null || !start.isValid()) return null;
    var box = start.getBoundingBox();
    if (index == 6) return box.getCenter().atY(-1936).south(4);
    return box.getCenter().atY(box.minY() + 16).east(3);
  }

  private static Block create(String name) {
    return BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:" + name));
  }

  static boolean restore(ServerLevel l, BlockPos home) {
    var axle = home.offset(11, 1, -10);
    if (!l.hasChunkAt(axle)
        || !l.getBlockState(axle).is(CRACKED_DEEPSLATE_BRICKS)
        || !l.getBlockState(axle.above()).is(BLAST_FURNACE)) return false;
    // Resolve the pending furnace data before replacing it. Leave player supplies alone.
    if (!(l.getBlockEntity(axle.above()) instanceof net.minecraft.world.Container inventory)
        || !inventory.isEmpty()) return false;
    var fixture = Guild.create && l.getBlockState(axle.below()).is(create("water_wheel"));
    l.setBlock(
        axle,
        fixture
            ? create("shaft").defaultBlockState().setValue(AXIS, Direction.Axis.Y)
            : COPPER_BULB.defaultBlockState().setValue(LIT, true),
        3);
    l.setBlock(
        axle.above(), (fixture ? create("millstone") : SMITHING_TABLE).defaultBlockState(), 3);
    return true;
  }

  private record Kit(Block base, Block wall, Block trim, Block roof, Block glass, Block accent) {}

  private static final Kit[] KITS = {
    new Kit(STONE_BRICKS, SPRUCE_PLANKS, STRIPPED_SPRUCE_LOG, CUT_COPPER, GLASS, HAY_BLOCK),
    new Kit(
        CALCITE,
        SMOOTH_QUARTZ,
        AMETHYST_BLOCK,
        PURPUR_BLOCK,
        MAGENTA_STAINED_GLASS,
        AMETHYST_BLOCK),
    new Kit(
        DEEPSLATE_BRICKS,
        POLISHED_ANDESITE,
        POLISHED_BLACKSTONE,
        EXPOSED_CUT_COPPER,
        ORANGE_STAINED_GLASS,
        COPPER_GRATE),
    new Kit(STONE_BRICKS, SNOW_BLOCK, PACKED_ICE, BLUE_ICE, LIGHT_BLUE_STAINED_GLASS, PACKED_ICE),
    new Kit(
        POLISHED_BLACKSTONE_BRICKS,
        RED_NETHER_BRICKS,
        POLISHED_BASALT,
        CRIMSON_HYPHAE,
        RED_STAINED_GLASS,
        SHROOMLIGHT),
    new Kit(
        CRACKED_STONE_BRICKS,
        DEEPSLATE_TILES,
        CHISELED_DEEPSLATE,
        OXIDIZED_CUT_COPPER,
        CYAN_STAINED_GLASS,
        SCULK)
  };

  private static final String[] FOES = {
    "hollowed",
    "ironbound_raider",
    "ashen_legion",
    "iron_sovereign",
    "tunnel_crawler",
    "scrap_golem",
    "rail_stalker",
    "iron_colossus"
  };

  private static final class Market extends StructurePiece {
    private final int city;
    private final boolean rails;

    Market(BlockPos p, int i) {
      super(
          COURT.get(),
          0,
          BoundingBox.fromCorners(
              Links.transport != null ? p.offset(-80, -15, -24) : p.offset(-18, -15, -18),
              Links.transport != null ? p.offset(80, 14, 24) : p.offset(18, 14, 18)));
      city = i;
      rails = Links.transport != null;
      setOrientation(Direction.SOUTH);
    }

    Market(CompoundTag t) {
      super(COURT.get(), t);
      city = t.getInt("City");
      rails = t.getBoolean("RailLine");
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext c, CompoundTag t) {
      t.putInt("City", city);
      t.putBoolean("RailLine", rails);
    }

    @Override
    public void postProcess(
        WorldGenLevel l,
        StructureManager sm,
        ChunkGenerator gen,
        RandomSource rng,
        BoundingBox area,
        ChunkPos cp,
        BlockPos start) {
      new Builder(l, area, rng).build();
    }

    // Each invocation writes only the current chunk. No mutable generation state on shared pieces.
    private final class Builder {
      final WorldGenLevel level;
      final BoundingBox area;
      final RandomSource rng;
      final Kit k = KITS[city];
      final Block lantern = Guild.LAMPS.get(city).get();
      final BlockPos center = boundingBox.getCenter().atY(boundingBox.minY() + 15);

      Builder(WorldGenLevel l, BoundingBox box, RandomSource random) {
        level = l;
        area = box;
        rng = random;
      }

      void put(int x, int y, int z, BlockState state) {
        var p = center.offset(x, y, z);
        if (area.isInside(p)) level.setBlock(p, state, 2);
      }

      void put(int x, int y, int z, Block b) {
        put(x, y, z, b.defaultBlockState());
      }

      void column(int x, int z, int lo, int hi, Block b) {
        for (int y = lo; y <= hi; y++) put(x, y, z, b);
      }

      void build() {
        for (int x = Math.max(-18, area.minX() - center.getX());
            x <= Math.min(18, area.maxX() - center.getX());
            x++)
          for (int z = Math.max(-18, area.minZ() - center.getZ());
              z <= Math.min(18, area.maxZ() - center.getZ());
              z++) {
            int u = Math.abs(x), v = Math.abs(z), d = Math.max(u, v), a = Math.min(u, v);
            boolean road = a <= 2;
            int vault = 14 - Math.max(0, d - 13);
            column(x, z, -2, 0, k.base);
            if (road) put(x, 0, z, a == 2 ? k.roof : POLISHED_ANDESITE);
            if (a == 3 && d % 5 == 0) put(x, 0, z, lantern);
            boolean gate = d >= 17 && road;
            if (d >= 17 && !gate) column(x, z, 1, vault, k.wall);
            else {
              column(x, z, 1, gate ? 4 : vault - 1, AIR);
              if (gate) column(x, z, 5, vault, k.trim);
              put(x, vault, z, x % 8 == 0 || z % 8 == 0 ? k.trim : k.base);
              if ((d == 16 || d == 18) && a == 3) column(x, z, 1, 8, k.trim);
              if (d == 17 && a == 2) put(x, 4, z, lantern);
            }
            if (city == 2 && d <= 12) {
              put(x, -15, z, k.base);
              column(x, z, -14, -3, d == 12 ? k.wall : AIR);
              if (d == 10 && a % 4 == 0) put(x, -15, z, lantern);
              if (d == 9 && a == 9) column(x, z, -14, -3, k.trim);
            }
          }
        for (int sx : new int[] {-1, 1})
          for (int sz : new int[] {-1, 1}) {
            pavilion(sx, sz);
            int x = 4 * sx, z = 4 * sz;
            column(x, z, 1, 4, k.trim);
            put(x, 5, z, lantern);
            put(x, 6, z, k.roof);
          }
        monument();
        // Two stops share a clear column from the market to its viewing gallery.
        for (int x = -5; x <= 5; x++) for (int z = 13; z <= 16; z++) put(x, 6, z, k.roof);
        if (Links.transport != null) {
          for (int y : new int[] {0, 6}) stop(y);
          column(0, 13, 0, 8, AIR);
        }
        if (city == 2) {
          column(0, 13, -15, 0, AIR);
          for (int z = 10; z <= 14; z++) {
            for (int x = -1; x <= 1; x++) {
              put(x, -15, z, k.base);
              column(x, z, -14, -11, AIR);
            }
          }
          if (Links.transport != null) {
            put(0, -15, 13, AIR);
            stop(-15);
          }
          spawn(3, 0, -14, 0, true);
        }
        if (Links.transport == null) {
          int lo = city == 2 ? -14 : 1;
          column(0, 14, lo, 6, k.wall);
          for (int y = lo; y <= 6; y++)
            put(0, y, 13, LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }
        // Passenger and supply siding. Keep its rails on a continuous bed.
        for (int x = -13; x <= 13; x++) {
          put(x, 0, -16, k.base);
          put(
              x,
              1,
              -16,
              RAIL.defaultBlockState()
                  .setValue(
                      RAIL_SHAPE,
                      net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST));
        }
        if (Guild.create) {
          for (int x = -13; x <= 13; x++) {
            put(x, 1, -15, Links.transport.track(create("track").defaultBlockState()));
            var rail = center.offset(x, 1, -15);
            if (area.isInside(rail)) {
              // Straight tracks have no turn data. Discard the pending worldgen marker.

              level.getChunk(rail).removeBlockEntity(rail);
              level.scheduleTick(rail, create("track"), 4);
            }
          }
        }
        for (int x : new int[] {-14, 14}) {
          put(x, 1, -16, k.trim);
          put(x, 2, -16, lantern);
        }
        if (Guild.create && city <= 3) {
          mill(-10, false);
          mill(11, true);
        } else {
          put(11, 2, -10, CRACKED_DEEPSLATE_BRICKS);
          put(11, 3, -10, BLAST_FURNACE);
        }
        spawn(0, -7, 1, -6, false);
        spawn(1, 7, 1, -6, false);
        spawn(2, -7, 1, 6, false);
        spawn(3, 7, 1, 6, false);
        spawn(4, 3, 1, 0, false);
        spawn(5, -3, 1, 0, false);
        if (rails && Links.transport != null) railLine();
        spawn(6, -2, 1, -8, false);
        spawn(7, 2, 1, -8, false);
        if (Links.transport != null) {
          machine(-2, 1, -11, "workshop", Direction.WEST);
          for (int x = -1; x <= 0; x++) machine(x, 1, -11, "roller_belt", Direction.WEST);
        } else {
          put(-2, 1, -11, SMITHING_TABLE);
          put(-1, 1, -11, BARREL);
        }
        if (city >= 4 || city == 2) spawn(city == 2 ? 1 : city == 4 ? 2 : 0, 14, 1, 3, true);
        createChest(
            level,
            area,
            rng,
            (rails ? 80 : 18) - 12,
            16,
            (rails ? 24 : 18) + 10,
            city == 5 ? BuiltInLootTables.ANCIENT_CITY : BuiltInLootTables.VILLAGE_TOOLSMITH);
      }

      void stop(int y) {
        put(
            0,
            y,
            14,
            Links.block("lift_station")
                .defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH));
        put(0, y, 15, Links.block("freight_dock"));
        put(
            0,
            y + 1,
            15,
            Links.block("lift_panel")
                .defaultBlockState()
                .setValue(HORIZONTAL_FACING, Direction.NORTH));
      }

      void machine(int x, int y, int z, String kind, Direction d) {
        put(x, y, z, Links.block(kind).defaultBlockState().setValue(HORIZONTAL_FACING, d));
      }

      void railLine() {
        // Structure references cover the whole district, edits remain local to the generating
        // chunk.
        int lo = Math.max(-80, area.minX() - center.getX()),
            hi = Math.min(80, area.maxX() - center.getX());
        for (int x = lo; x <= hi; x++) {
          int u = Math.abs(x), a = Math.abs(u - 64);
          int z0 = area.minZ() - center.getZ(), z1 = area.maxZ() - center.getZ();
          if (a <= 16)
            for (int z = Math.max(-20, z0); z <= Math.min(9, z1); z++) {
              boolean edge = a == 16 || z == -20 || z == 9;
              put(x, 0, z, k.base);
              column(x, z, 1, 8, edge ? k.wall : AIR);
              put(x, 9, z, k.roof);
              if (!edge && x % 5 == 0 && z % 5 == 0) put(x, 9, z, lantern);
              if (z == 6 && a % 4 == 0) column(x, z, 1, 6, k.trim);
              if (z == 7 && a < 15) put(x, 1, z, x > 0 ? IRON_BARS : SPRUCE_PLANKS);
            }
          if (u > 70 || z0 > -13 || z1 < -19) continue;
          if (u >= 14)
            for (int z = -19; z <= -13; z++) {
              boolean tunnel = u > 18 && u < 50;
              if (!tunnel && z >= -14 && u < 18) continue;
              put(x, 0, z, k.base);
              if (tunnel && (z == -19 || z == -13))
                column(x, z, 1, 6, x % 5 == 0 ? k.trim : k.wall);
              else if (z <= -15 || tunnel) column(x, z, 1, 6, AIR);
              if (tunnel || z <= -15)
                put(x, 7, z, x % 5 == 0 ? (z == -16 ? lantern : k.trim) : k.base);
            }
          if (u <= 13) {
            column(x, -16, 2, 6, AIR);
            column(x, -15, 2, 6, AIR);
            column(x, -17, 1, 5, AIR);
            column(x, -18, 1, 5, k.wall);
          }
          if (u >= 14) {
            put(x, 0, -16, k.base);
            put(
                x,
                1,
                -16,
                RAIL.defaultBlockState()
                    .setValue(
                        RAIL_SHAPE,
                        net.minecraft.world.level.block.state.properties.RailShape.EAST_WEST));
            if (Guild.create) {
              put(x, 1, -15, Links.transport.track(create("track").defaultBlockState()));
              var pos = center.offset(x, 1, -15);
              if (area.isInside(pos)) {
                level.getChunk(pos).removeBlockEntity(pos);
                level.scheduleTick(pos, create("track"), 4);
              }
            }
          }
          if (u == 25) machine(x, 0, -16, "rail_signal", Direction.EAST);
          if (x >= 36 && x <= 38) {
            put(x, 1, -16, CRACKED_DEEPSLATE_BRICKS);
            put(x, 1, -15, GRAVEL);
            put(x, 2, -15, GRAVEL);
            put(x, 1, -17, COBBLESTONE);
          }
        }
        for (int x : new int[] {-64, 0, 1, 64}) {
          var d = x == -64 || x == 1 ? Direction.EAST : Direction.WEST;
          machine(x, 4, -16, "depot", d);
          machine(x, 4, -17, "warehouse", d);
          put(x, 5, -16, lantern);
        }
        for (int x : new int[] {-64, 0, 64}) {
          machine(x + 5, 1, -1, "builders_yard", Direction.EAST);
          if (x != 0) {
            for (int sign : new int[] {-1, 1}) {
              column(x + sign * 5, -12, 1, 5, k.trim);
              column(x + sign * 5, -6, 1, 5, k.trim);
              put(x + sign * 5, 5, -9, lantern);
              column(x + sign * 7, 3, 1, 6, k.trim);
              put(x + sign * 6, 1, 3, x > 0 ? BLAST_FURNACE : BARREL);
            }
            for (int dx = -5; dx <= 5; dx++)
              for (int z = -12; z <= -6; z++)
                if (x < 0 || Math.floorMod(dx + z, 4) != 0) put(x + dx, 6, z, k.roof);
            machine(x - 4, 1, -8, "crusher", Direction.EAST);
            machine(x + 4, 1, -8, "industrial_smelter", Direction.WEST);
            machine(x - 3, 1, -8, "workshop", Direction.EAST);
            machine(x + 3, 1, -8, "warehouse", Direction.WEST);
            if (x < 0) {
              spawn(8, x, 1, -12, false);
              spawn(11, x + 4, 1, 0, false);
              spawn(10, x - 3, 1, -4, false);
              spawn(13, x + 2, 1, -5, false);
            } else {
              spawn(7, x, 1, 0, true);
              spawn(5, x - 6, 1, -6, true);
              spawn(5, x + 6, 1, -6, true);
            }
          }
          if (Guild.create) {
            int sx = x + 3;
            put(sx, 1, -12, create("track_station"));
            var anchor = center.offset(sx, 1, -12);
            if (area.isInside(anchor)) Links.transport.station(level, anchor, x != 64);
          }
        }
        for (int i = 8; i <= 13; i++) spawn(i, (i - 8) * 2 - 5, 1, -10, false);
        spawn(4, 31, 1, -17, true);
        spawn(6, 44, 1, -17, true);
      }

      void mill(int x, boolean damaged) {
        int z = -10;
        // Upward wheel and a narrow, one-way west race. The spring lies inside this piece.
        for (int dz = -3; dz <= 3; dz++)
          for (int dx = -2; dx <= 0; dx++) {
            put(x + dx, 0, z + dz, k.base);
            put(x + dx, 1, z + dz, dx == -1 && Math.abs(dz) < 3 ? AIR : k.trim);
          }
        put(x, 1, z, create("water_wheel").defaultBlockState().setValue(FACING, Direction.UP));
        put(
            x,
            2,
            z,
            damaged
                ? CRACKED_DEEPSLATE_BRICKS.defaultBlockState()
                : create("shaft").defaultBlockState().setValue(AXIS, Direction.Axis.Y));
        put(x, 3, z, damaged ? BLAST_FURNACE : create("millstone"));
        put(x, 4, z, HOPPER);
        put(x, 5, z, BARREL);
        put(x + 1, 1, z, BARREL);
        put(x + 1, 2, z, HOPPER);
        put(x + 1, 3, z, Links.transport.outlet(create("andesite_funnel").defaultBlockState()));
        put(x - 1, 1, z - 2, WATER);
        var source = center.offset(x - 1, 1, z - 2);
        if (area.isInside(source))
          level.scheduleTick(source, net.minecraft.world.level.material.Fluids.WATER, 5);
        var wheel = center.offset(x, 1, z);
        if (area.isInside(wheel)) level.scheduleTick(wheel, create("water_wheel"), 20);
      }

      void spawn(int i, int x, int y, int z, boolean hostile) {
        var pos = center.offset(x, y, z);
        if (!area.isInside(pos)) return;
        if (hostile && level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) return;
        var mob =
            hostile
                ? Links.mob(FOES[i], level.getLevel())
                : Guild.person(i).create(level.getLevel());
        if (mob == null) return;
        mob.moveTo(pos, 0, 0);
        mob.setPersistenceRequired();
        if (mob instanceof Citizen citizen)
          citizen.settle(center.above().east(Math.abs(x) > 46 ? Integer.signum(x) * 64 : 0));
        else mob.restrictTo(pos, i == 3 ? 11 : 12);
        level.addFreshEntityWithPassengers(mob);
      }

      void pavilion(int sx, int sz) {
        for (int a = 6; a <= 14; a++)
          for (int b = 6; b <= 14; b++) {
            int x = a * sx, z = b * sz;
            boolean corner = (a == 6 || a == 14) && (b == 6 || b == 14);
            boolean ruined = city == 5 && Math.floorMod(13 * x + 7 * z, 9) < 4;
            int h = city == 3 && corner ? 9 : city == 2 ? 7 : 5;
            if (corner) column(x, z, 1, ruined ? 3 : h, k.trim);
            else if (a == 14 || b == 14) {
              column(x, z, 1, ruined ? 2 : h, k.wall);
              if (!ruined) put(x, 3, z, k.glass);
            } else if ((a == 6 || b == 6) && Math.abs(a - b) >= 3) put(x, 1, z, k.roof);
            if (!ruined) {
              int ridge =
                  city == 0
                      ? Math.min(a - 6, 14 - a) / 2
                      : city == 1 || city == 4
                          ? Math.min(Math.min(a - 6, 14 - a), Math.min(b - 6, 14 - b))
                          : 0;
              put(x, h + ridge, z, corner ? lantern : (a + b) % 5 == 0 ? k.accent : k.roof);
              if (city == 3 && (a == 14 || b == 14) && (a + b) % 2 == 0) put(x, h + 1, z, k.trim);
            }
          }
        put(7 * sx, 1, 13 * sz, BARREL);
        put(8 * sx, 1, 13 * sz, sz < 0 ? STONECUTTER : sx < 0 ? SMITHING_TABLE : CARTOGRAPHY_TABLE);
        put(13 * sx, 1, 8 * sz, lantern);
        put(13 * sx, 1, 9 * sz, CRAFTING_TABLE);
        if (city == 2) {
          column(13 * sx, 12 * sz, 1, 10, k.trim);
          put(13 * sx, 11, 12 * sz, lantern);
        }
      }

      void monument() {
        for (int x = -2; x <= 2; x++)
          for (int z = -2; z <= 2; z++) {
            int d = Math.max(Math.abs(x), Math.abs(z));
            if (d == 2) {
              put(x, 1, z, k.trim);
              continue;
            }
            int h =
                switch (city) {
                  case 0 -> d == 0 ? 6 : 1;
                  case 1 -> d == 0 ? 10 : 3 + Math.floorMod(x * 2 + z, 4);
                  case 2 -> d == 0 ? 10 : 4;
                  case 3 -> d == 0 ? 8 : 2;
                  case 4 -> d == 0 ? 9 : 5;
                  default -> d == 0 ? 5 : Math.floorMod(x + z, 3) + 1;
                };
            column(x, z, 1, h, d == 0 ? k.trim : k.accent);
            put(x, h, z, lantern);
            if (city == 2 && d > 0) put(x, 2, z, BLAST_FURNACE);
          }
        if (city == 0) for (int x = -2; x <= 2; x++) put(x, 6, 0, k.roof);
        if (city == 3) for (int z = -2; z <= 2; z++) put(0, 7, z, k.glass);
      }
    }
  }
}
