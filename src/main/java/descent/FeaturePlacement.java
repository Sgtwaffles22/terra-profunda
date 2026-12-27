package descent;

import static net.minecraft.world.level.levelgen.placement.PlacementModifierType.*;

import descent.FeatureBridge.*;
import java.util.*;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.*;

/** Keep the configured feature and its placement filters. Adapt the vertical sampling. */
final class FeaturePlacement {
  static void place(WorldGenRegion level, ChunkGenerator generator, ChunkAccess chunk, Rule rule) {
    var cp = chunk.getPos();
    var origin = cp.getBlockAt(0, rule.low(), 0);
    var rng =
        RandomSource.create(
            Terrain.hash(level.getSeed(), cp.x, rule.id().toString().hashCode(), cp.z));
    var ctx = new PlacementContext(level, generator, Optional.of(rule.placed()));
    var mods = rule.placed().placement();
    boolean height =
        mods.stream()
            .anyMatch(
                m ->
                    m.type() == HEIGHTMAP
                        || m.type() == HEIGHT_RANGE
                        || m.type() == COUNT_ON_EVERY_LAYER);
    boolean square = mods.stream().anyMatch(m -> m.type() == IN_SQUARE);
    int attempts =
        rule.attempts() >= 0
            ? rule.attempts()
            : mods.stream().anyMatch(m -> m.type() == COUNT_ON_EVERY_LAYER) ? 16 : 1;
    Stream<BlockPos> positions =
        Stream.generate(() -> origin).limit(Math.min(rule.cap(), attempts));
    // Entries without an explicit height still need a deep position after their
    // horizontal scatter and before any substrate or environment checks.
    boolean implicit = !height;
    for (var mod : mods) {
      var type = mod.type();
      if (implicit
          && type != COUNT
          && type != NOISE_BASED_COUNT
          && type != NOISE_THRESHOLD_COUNT
          && type != IN_SQUARE
          && type != RARITY_FILTER) {
        positions = implicitAnchor(positions, square, chunk, rng, rule);
        implicit = false;
      }
      // Check the actual destination after all offsets, including inherited custom biomes.
      if (type == BIOME_FILTER) continue;
      if (type == COUNT || type == NOISE_BASED_COUNT || type == NOISE_THRESHOLD_COUNT) {
        if (rule.attempts() < 0)
          positions = positions.flatMap(p -> mod.getPositions(ctx, rng, p)).limit(rule.cap());
      } else if (type == HEIGHTMAP || type == HEIGHT_RANGE || type == COUNT_ON_EVERY_LAYER) {
        if (!square) positions = positions.map(p -> scatter(p, rng));
        if (type == HEIGHT_RANGE && rule.mode() == Mode.AUTO)
          positions =
              positions
                  .flatMap(p -> mod.getPositions(ctx, rng, p))
                  .flatMap(p -> anchor(p, chunk, rng, rule, p.getY() >= 0 && p.getY() <= 39));
        else positions = positions.flatMap(p -> anchor(p, chunk, rng, rule, false));
      } else {
        positions = positions.flatMap(p -> mod.getPositions(ctx, rng, p)).limit(rule.cap());
      }
    }
    if (implicit) positions = implicitAnchor(positions, square, chunk, rng, rule);
    var configured = rule.placed().feature().value();
    var used = new HashSet<Long>();
    positions
        .limit(rule.cap())
        .forEach(
            p -> {
              if (p.getY() < rule.low()
                  || p.getY() > rule.high()
                  || (p.getX() >> 4) != cp.x
                  || (p.getZ() >> 4) != cp.z
                  || !rule.targets().contains(level.getBiome(p))
                  || !used.add(p.asLong())) return;
              configured.place(level, generator, rng, p);
            });
  }

  private static Stream<BlockPos> implicitAnchor(
      Stream<BlockPos> positions, boolean square, ChunkAccess chunk, RandomSource rng, Rule rule) {
    return positions.flatMap(p -> anchor(square ? p : scatter(p, rng), chunk, rng, rule, false));
  }

  private static BlockPos scatter(BlockPos p, RandomSource random) {
    return p.offset(random.nextInt(16), 0, random.nextInt(16));
  }

  private static Stream<BlockPos> anchor(
      BlockPos p, ChunkAccess chunk, RandomSource rng, Rule rule, boolean sea) {
    if ((p.getX() >> 4) != chunk.getPos().x || (p.getZ() >> 4) != chunk.getPos().z)
      return Stream.empty();
    Mode mode = rule.mode();
    if (mode == Mode.AUTO) {
      var kind = rule.placed().feature().value().feature();
      if (kind == Feature.SPRING) mode = Mode.BURIED;
      else if (sea && rule.low() <= -1952 && rng.nextInt(4) != 0) mode = Mode.LAVA;
      else if (kind == Feature.TREE || kind == Feature.RANDOM_PATCH || kind == Feature.SIMPLE_BLOCK)
        mode = Mode.FLOOR;
      else
        mode =
            switch (rng.nextInt(6)) {
              case 0 -> Mode.CEILING;
              case 1 -> Mode.RANDOM;
              default -> Mode.FLOOR;
            };
    }
    int low = rule.low(), high = rule.high();
    if (mode == Mode.LAVA) high = Math.min(high, -1952);
    if (high < low) return Stream.empty();
    int y = low + rng.nextInt(high - low + 1);
    if (mode == Mode.RANDOM) return Stream.of(p.atY(y));
    int step = mode == Mode.CEILING ? 1 : -1;
    var pos = new BlockPos.MutableBlockPos();
    for (int i = 0; i < 48 && y >= low && y <= high; i++, y += step) {
      var state = chunk.getBlockState(pos.set(p.getX(), y, p.getZ()));
      if (mode == Mode.BURIED) {
        if (state.isSolid() && !state.is(Blocks.BEDROCK)) return Stream.of(pos.immutable());
        continue;
      }
      if (mode == Mode.LAVA ? !state.is(Blocks.LAVA) : !state.isAir()) continue;
      var base = chunk.getBlockState(pos.setY(y + step));
      if (base.isSolid() && !base.is(Blocks.BEDROCK)) return Stream.of(pos.setY(y).immutable());
    }
    return Stream.empty();
  }

  private FeaturePlacement() {}
}
