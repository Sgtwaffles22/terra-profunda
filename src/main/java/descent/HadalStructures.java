package descent;

import static net.minecraft.world.level.block.Blocks.*;

import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;

/** Align vanilla structures after the vanilla biome test, before recording their starts. */
public final class HadalStructures {
  private HadalStructures() {}

  public interface SeabedPiece {
    void descent$anchor(int y);

    boolean descent$anchored();
  }

  private static final int MONUMENT_MARGIN = 3;
  private static final int MAX_CUT = 56;
  private static final LevelHeightAccessor SHELF = LevelHeightAccessor.create(-64, 144);
  private static final LevelHeightAccessor WATERLINE = LevelHeightAccessor.create(48, 32);

  // Carving can lower the original Minecraft seabed, never raise it. A shallow
  // prediction (including the no-cut sentinel) must therefore include the
  // native floor. Below vanilla rock, only check for land piercing the surface.
  private static int bedAt(GenerationContext ctx, int x, int z, int planned) {
    int natural =
        planned < -64
                && ctx.chunkGenerator()
                    instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator noise
            ? OceanIslet.waterline(noise, ctx.randomState(), x, z)
            : ctx.chunkGenerator()
                    .getBaseHeight(
                        x,
                        z,
                        Heightmap.Types.OCEAN_FLOOR_WG,
                        planned < -64 ? WATERLINE : SHELF,
                        ctx.randomState())
                - 1;
    if (natural >= 62
        && ctx.biomeSource() instanceof Strata source
        && source.refined
        && ctx.chunkGenerator()
            instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator generator
        && OceanIslet.remove(generator, ctx.randomState(), source, x, z, natural, planned))
      return planned;
    return natural >= 62 ? 63 : Math.min(planned, natural);
  }

  // The carved floor is bilinear between lattice nodes. Bound both the cut and
  // the fill across the entire terrace and one more cell on every side. A
  // corner-only check can miss a narrow trench running under a large building.
  private static boolean terraceFits(
      GenerationContext ctx, Strata source, BoundingBox box, int bed, int margin) {
    var climate = ctx.randomState().sampler();
    int allowance = bed < 0 && source.flatOceans ? 2 : 6;
    int pad = margin + 4;
    for (int x = (box.minX() - pad) & ~3; x <= box.maxX() + pad + 3; x += 4)
      for (int z = (box.minZ() - pad) & ~3; z <= box.maxZ() + pad + 3; z += 4) {
        int planned = HadalOcean.node(climate, x, z, source);
        if (planned < bed - allowance
            || (planned < -64 && planned > bed + allowance)
            || !source.getNoiseBiome(x >> 2, 15, z >> 2, climate).is(BiomeTags.IS_OCEAN))
          return false;
        int floor = bedAt(ctx, x, z, planned);
        // The placement pass preserves the uppermost coastal blocks. Never
        // excavate below one of those blocks and leave a suspended cap.
        if (floor > MAX_CUT || Math.abs(floor - bed) > allowance) return false;
      }
    return true;
  }

  // Cold ruins contain several overlaid templates. Keep all overlapping pieces
  // at one elevation, but let separate buildings in the cluster follow the slope.
  private static boolean settle(GenerationContext ctx, java.util.List<StructurePiece> pieces) {
    var source = (Strata) ctx.biomeSource();
    var climate = ctx.randomState().sampler();
    var remaining = new java.util.ArrayList<>(pieces);
    while (!remaining.isEmpty()) {
      var group = new java.util.ArrayList<StructurePiece>();
      group.add(remaining.removeFirst());
      for (int i = 0; i < group.size(); i++) {
        var b = group.get(i).getBoundingBox();
        for (int k = remaining.size() - 1; k >= 0; k--) {
          var other = remaining.get(k);
          if (other.getBoundingBox().intersects(b.minX(), b.minZ(), b.maxX(), b.maxZ()))
            group.add(remaining.remove(k));
        }
      }
      var footprint =
          BoundingBox.encapsulatingBoxes(
                  group.stream().map(StructurePiece::getBoundingBox).toList())
              .orElseThrow();
      var center = footprint.getCenter();
      int x = center.getX(), z = center.getZ();
      int y = bedAt(ctx, x, z, HadalOcean.seabed(climate, x, z, source)) + 1;
      int base = Math.clamp(y, source.seaFloor() + 1, Math.min(54, 63 - footprint.getYSpan()));
      if (y > MAX_CUT + 1 || !terraceFits(ctx, source, footprint, base - 1, 0)) {
        // Never register a start without its main building. A detached
        // satellite may be skipped without dropping the rest of the cluster.
        if (group.getFirst() == pieces.getFirst()) return false;
        continue;
      }
      for (var piece : group) ((SeabedPiece) piece).descent$anchor(base);
    }
    return true;
  }

  public interface Monument {
    void descent$place(int base);

    boolean descent$placed();
  }

  public static Optional<GenerationStub> place(
      Structure structure, GenerationContext ctx, GenerationStub stub) {
    var source = (Strata) ctx.biomeSource();
    var registry = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE);
    boolean monument = registry.get(BuiltinStructures.OCEAN_MONUMENT) == structure;
    boolean ruin =
        structure == registry.get(BuiltinStructures.OCEAN_RUIN_COLD)
            || structure == registry.get(BuiltinStructures.OCEAN_RUIN_WARM);
    boolean seabed =
        ruin
            || structure == registry.get(BuiltinStructures.SHIPWRECK)
            || structure == registry.get(BuiltinStructures.RUINED_PORTAL_OCEAN);
    if (!seabed && !monument && registry.get(BuiltinStructures.TRIAL_CHAMBERS) != structure) {
      if (structure == registry.get(BuiltinStructures.SHIPWRECK_BEACHED)) return Optional.of(stub);
      return SurfaceFoundations.check(structure, ctx, stub, source);
    }
    if (source.options.depth() == 0 && (seabed || monument)) return Optional.of(stub);
    var builder = stub.getPiecesBuilder();
    if (builder.isEmpty()) return Optional.empty();
    var climate = ctx.randomState().sampler();
    var box = builder.getBoundingBox();
    int dy;
    if (seabed) {
      var pieces = builder.build().pieces();
      if (pieces.stream().allMatch(SeabedPiece.class::isInstance)) {
        if (!settle(ctx, pieces)) return Optional.empty();
        if (ruin) {
          // Preserve vanilla template order, especially cold-ruin overlays.
          builder.clear();
          for (var piece : pieces)
            if (((SeabedPiece) piece).descent$anchored()) builder.addPiece(piece);
        }
      }
      return Optional.of(
          new GenerationStub(
              stub.position().atY(pieces.getFirst().getBoundingBox().minY()),
              Either.right(builder)));
    }
    if (monument) {
      var center = box.getCenter();
      int x = center.getX(), z = center.getZ();
      int floor = bedAt(ctx, x, z, HadalOcean.seabed(climate, x, z, source));
      // Leave at least three blocks of water above the 23-block tower.
      int base = Math.clamp(floor + 1, source.seaFloor() + 1, 37);
      if (floor > MAX_CUT || !terraceFits(ctx, source, box, base - 1, MONUMENT_MARGIN))
        return Optional.empty();
      var piece = builder.build().pieces().getFirst();
      if (!(piece instanceof Monument building)) return Optional.empty();
      building.descent$place(base);
      dy = base - stub.position().getY();
    } else {
      // Allow for the full layout, the stone surround, and the center of any
      // neighboring monument whose levelled terrace could cross this footprint.
      int bed = 0;
      for (int x = (box.minX() - 40) & ~3; x <= box.maxX() + 44; x += 4)
        for (int z = (box.minZ() - 40) & ~3; z <= box.maxZ() + 44; z += 4) {
          bed = Math.min(bed, HadalOcean.node(climate, x, z, source));
          // The lowest point can only drop as the search expands.
          if (bed - 14 - (box.maxY() - box.minY()) - 8 <= source.top()) return Optional.empty();
        }
      dy = Math.min(0, bed - 14 - box.maxY());
      if (box.minY() + dy - 8 <= source.top()) return Optional.empty();
      if (dy != 0) StructureBridge.shift(builder, dy);
    }
    return Optional.of(new GenerationStub(stub.position().offset(0, dy, 0), Either.right(builder)));
  }

  public static void finish(ChunkAccess c, StructureManager structures, Climate.Sampler climate) {
    if (!c.hasAnyStructureReferences() || !structures.shouldGenerateStructures()) return;
    var registry = structures.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var trial = registry.get(BuiltinStructures.TRIAL_CHAMBERS);
    var monument = registry.get(BuiltinStructures.OCEAN_MONUMENT);
    var wreck = registry.get(BuiltinStructures.SHIPWRECK);
    var warm = registry.get(BuiltinStructures.OCEAN_RUIN_WARM);
    var cold = registry.get(BuiltinStructures.OCEAN_RUIN_COLD);
    var portal = registry.get(BuiltinStructures.RUINED_PORTAL_OCEAN);
    for (var start :
        structures.startsForStructure(
            c.getPos(),
            s ->
                s == trial
                    || s == monument
                    || s == wreck
                    || s == warm
                    || s == cold
                    || s == portal)) {
      var prepared = new java.util.HashSet<BoundingBox>();
      for (var piece : start.getPieces()) {
        if (start.getStructure() == trial) surround(c, piece.getBoundingBox());
        else if (piece instanceof Monument m && m.descent$placed())
          terrace(c, piece.getBoundingBox(), climate, MONUMENT_MARGIN);
        else if (piece instanceof SeabedPiece m
            && m.descent$anchored()
            && prepared.add(piece.getBoundingBox())) terrace(c, piece.getBoundingBox(), climate, 0);
      }
    }
  }

  // Extend the vanilla rock surround through the custom cave layers.
  private static void surround(ChunkAccess c, BoundingBox box) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    for (int x = Math.max(x0, box.minX() - 6); x <= Math.min(x0 + 15, box.maxX() + 6); x++)
      for (int z = Math.max(z0, box.minZ() - 6); z <= Math.min(z0 + 15, box.maxZ() + 6); z++) {
        int dx = Math.max(0, Math.max(x - box.maxX(), box.minX() - x));
        int dz = Math.max(0, Math.max(z - box.maxZ(), box.minZ() - z));
        int radius = 36 - dx * dx - dz * dz;
        if (radius < 0) continue;
        int pad = (int) Math.sqrt(radius);
        for (int y = box.minY() - pad; y <= box.maxY() + pad; y++) {
          var section = c.getSection(c.getSectionIndex(y));
          var old = section.getBlockState(x & 15, y & 15, z & 15);
          if (!old.hasBlockEntity()
              && (!old.isSolid() || !old.getFluidState().isEmpty() || y > box.maxY())) {
            var state = (y < 0 ? DEEPSLATE : STONE).defaultBlockState();
            Support.record(c, x & 15, y, z & 15, state);
            section.setBlockState(x & 15, y & 15, z & 15, state, false);
          }
        }
      }
  }

  private static void terrace(ChunkAccess c, BoundingBox box, Climate.Sampler climate, int margin) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    if (!box.intersects(x0 - margin, z0 - margin, x0 + 15 + margin, z0 + 15 + margin)) return;
    int bed = box.minY() - 1;
    var map = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    var rock = (bed < -300 ? DEEPSLATE : STONE).defaultBlockState();
    var sand = SAND.defaultBlockState();
    var water = WATER.defaultBlockState();
    int highest = bed;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        if (x + x0 < box.minX() - margin
            || x + x0 > box.maxX() + margin
            || z + z0 < box.minZ() - margin
            || z + z0 > box.maxZ() + margin) continue;
        int old = map.getHighestTaken(x, z);
        highest = Math.max(highest, old);
        // Leveling runs after Marine.sand. Build from the bottom up so the
        // matching sand cap always rests on rock, even on the downhill side.
        for (int y = Math.min(bed - 6, old); y <= bed; y++) {
          var state = y > bed - Marine.SAND_DEPTH ? sand : rock;
          Support.record(c, x, y, z, state);
          c.getSection(c.getSectionIndex(y)).setBlockState(x, y & 15, z, state, false);
        }
        for (int y = bed + 1; y <= Math.min(MAX_CUT, Math.max(old, bed + 26)); y++) {
          Support.record(c, x, y, z, water);
          c.getSection(c.getSectionIndex(y)).setBlockState(x, y & 15, z, water, false);
        }
        if (old > bed && old <= MAX_CUT) map.update(x, old, z, water);
        if (old < bed) map.update(x, bed, z, sand);
      }

    // A terrace cut into a slope exposes new water below the former cave ceiling.
    // Continue the surface ocean biome through that water as well.
    for (int y = bed & ~15; y < Math.min(highest, 0); y += 16) {
      var section = c.getSection(c.getSectionIndex(y));
      section.fillBiomesFromNoise(
          (qx, qy, qz, s) -> {
            int x = qx * 4 + 2, z = qz * 4 + 2, h = qy * 4 + 2;
            if (h >= bed
                && x >= box.minX() - margin
                && x <= box.maxX() + margin
                && z >= box.minZ() - margin
                && z <= box.maxZ() + margin) return c.getNoiseBiome(qx, 15, qz);
            return section.getNoiseBiome(qx & 3, qy & 3, qz & 3);
          },
          climate,
          x0 >> 2,
          y >> 2,
          z0 >> 2);
    }
  }
}
