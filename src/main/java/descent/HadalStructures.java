package descent;

import static net.minecraft.world.level.block.Blocks.*;

import com.mojang.datafixers.util.Either;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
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

  // Cold ruins contain several overlaid templates. Keep all overlapping pieces
  // at one elevation, but let separate buildings in the cluster follow the slope.
  private static void settle(GenerationContext ctx, java.util.List<StructurePiece> pieces) {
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
      var center =
          BoundingBox.encapsulatingBoxes(
                  group.stream().map(StructurePiece::getBoundingBox).toList())
              .orElseThrow()
              .getCenter();
      int x = center.getX(), z = center.getZ();
      int y = HadalOcean.seabed(ctx.randomState().sampler(), x, z, (Strata) ctx.biomeSource()) + 1;
      if (y > 0)
        y =
            Math.min(
                y,
                ctx.chunkGenerator()
                    .getBaseHeight(
                        x,
                        z,
                        Heightmap.Types.OCEAN_FLOOR_WG,
                        ctx.heightAccessor(),
                        ctx.randomState()));
      int base = Math.clamp(y, ((Strata) ctx.biomeSource()).seaFloor() + 1, 54);
      for (var piece : group) ((SeabedPiece) piece).descent$anchor(base);
    }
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
    boolean seabed =
        structure == registry.get(BuiltinStructures.SHIPWRECK)
            || structure == registry.get(BuiltinStructures.OCEAN_RUIN_COLD)
            || structure == registry.get(BuiltinStructures.OCEAN_RUIN_WARM);
    if (!seabed && !monument && registry.get(BuiltinStructures.TRIAL_CHAMBERS) != structure)
      return Optional.of(stub);
    if ((seabed || monument)
        && source.modern
        && source.options.islands()
        && Marine.cone(
            ctx.randomState().sampler(), stub.position().getX(), stub.position().getZ(), source))
      return Optional.empty();
    if (source.options.depth() == 0 && (seabed || monument)) return Optional.of(stub);
    var builder = stub.getPiecesBuilder();
    if (builder.isEmpty()) return Optional.empty();
    var climate = ctx.randomState().sampler();
    var box = builder.getBoundingBox();
    int dy;
    if (seabed) {
      var pieces = builder.build().pieces();
      if (pieces.stream().allMatch(SeabedPiece.class::isInstance)) settle(ctx, pieces);
      return Optional.of(
          new GenerationStub(
              stub.position().atY(pieces.getFirst().getBoundingBox().minY()),
              Either.right(builder)));
    }
    if (monument) {
      var center = box.getCenter();
      int floor = HadalOcean.seabed(climate, center.getX(), center.getZ(), source);
      // Keep the 23-block tower submerged even on the inner shelf.
      int base = Math.min(31, Math.min(stub.position().getY(), floor + 1));
      if (base < source.seaFloor() + 1) base = source.seaFloor() + 1;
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
    for (var start :
        structures.startsForStructure(
            c.getPos(), s -> s == trial || s == monument || s == wreck || s == warm || s == cold)) {
      var prepared = new java.util.HashSet<BoundingBox>();
      for (var piece : start.getPieces()) {
        if (start.getStructure() == trial) surround(c, piece.getBoundingBox());
        else if (piece instanceof Monument m && m.descent$placed())
          terrace(c, piece.getBoundingBox(), climate, 3);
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
              && (!old.isSolid() || !old.getFluidState().isEmpty() || y > box.maxY()))
            section.setBlockState(
                x & 15, y & 15, z & 15, (y < 0 ? DEEPSLATE : STONE).defaultBlockState(), false);
        }
      }
  }

  private static void terrace(ChunkAccess c, BoundingBox box, Climate.Sampler climate, int margin) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    if (!box.intersects(x0 - margin, z0 - margin, x0 + 15 + margin, z0 + 15 + margin)) return;
    int bed = box.minY() - 1;
    var map = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    var rock = (bed < -300 ? DEEPSLATE : STONE).defaultBlockState();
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
        // Fill the downhill side all the way to rock. Cut into the uphill side.
        for (int y = Math.min(bed - 6, old); y <= bed; y++)
          c.getSection(c.getSectionIndex(y)).setBlockState(x, y & 15, z, rock, false);
        for (int y = bed + 1; y <= Math.min(56, Math.max(old, bed + 26)); y++)
          c.getSection(c.getSectionIndex(y)).setBlockState(x, y & 15, z, water, false);
        if (old > bed && old <= 56) map.update(x, old, z, water);
        if (old < bed) map.update(x, bed, z, rock);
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
