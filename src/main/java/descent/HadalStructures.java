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

  public interface Monument {
    void descent$place(int base);

    boolean descent$placed();
  }

  public static Optional<GenerationStub> place(
      Structure structure, GenerationContext ctx, GenerationStub stub) {
    var registry = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE);
    boolean monument = registry.get(BuiltinStructures.OCEAN_MONUMENT) == structure;
    if (!monument && registry.get(BuiltinStructures.TRIAL_CHAMBERS) != structure)
      return Optional.of(stub);
    var builder = stub.getPiecesBuilder();
    if (builder.isEmpty()) return Optional.empty();
    var climate = ctx.randomState().sampler();
    var box = builder.getBoundingBox();
    int dy;
    if (monument) {
      var center = box.getCenter();
      int floor = HadalOcean.floor(climate, center.getX(), center.getZ());
      // Keep the 23-block tower submerged even on the inner shelf.
      int base = Math.min(31, Math.min(stub.position().getY(), floor + 1));
      if (base < HadalOcean.FLOOR + 1) base = HadalOcean.FLOOR + 1;
      var piece = builder.build().pieces().getFirst();
      if (!(piece instanceof Monument building)) return Optional.empty();
      building.descent$place(base);
      dy = base - stub.position().getY();
    } else {
      // Allow for the full layout, the stone surround, and the center of any
      // neighboring monument whose levelled terrace could cross this footprint.
      int bed = 0;
      for (int x = (box.minX() - 40) & ~3; x <= box.maxX() + 44; x += 4)
        for (int z = (box.minZ() - 40) & ~3; z <= box.maxZ() + 44; z += 4)
          bed = Math.min(bed, HadalOcean.floor(climate, x, z));
      dy = Math.min(0, bed - 14 - box.maxY());
      if (box.minY() + dy - 8 <= Depth.HADAL_TOP) return Optional.empty();
      if (dy != 0) StructureBridge.shift(builder, dy);
    }
    return Optional.of(new GenerationStub(stub.position().offset(0, dy, 0), Either.right(builder)));
  }

  public static void finish(ChunkAccess c, StructureManager structures, Climate.Sampler climate) {
    if (!c.hasAnyStructureReferences() || !structures.shouldGenerateStructures()) return;
    var registry = structures.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var trial = registry.get(BuiltinStructures.TRIAL_CHAMBERS);
    var monument = registry.get(BuiltinStructures.OCEAN_MONUMENT);
    for (var start : structures.startsForStructure(c.getPos(), s -> s == trial || s == monument)) {
      for (var piece : start.getPieces()) {
        if (start.getStructure() == trial) surround(c, piece.getBoundingBox());
        else if (piece instanceof Monument m && m.descent$placed())
          terrace(c, piece.getBoundingBox(), climate);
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

  private static void terrace(ChunkAccess c, BoundingBox box, Climate.Sampler climate) {
    int x0 = c.getPos().getMinBlockX(), z0 = c.getPos().getMinBlockZ();
    int bed = box.minY() - 1;
    var map = c.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
    var rock = (bed < -300 ? DEEPSLATE : STONE).defaultBlockState();
    var water = WATER.defaultBlockState();
    int highest = bed;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        if (x + x0 < box.minX() - 3
            || x + x0 > box.maxX() + 3
            || z + z0 < box.minZ() - 3
            || z + z0 > box.maxZ() + 3) continue;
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
                && x >= box.minX() - 3
                && x <= box.maxX() + 3
                && z >= box.minZ() - 3
                && z <= box.maxZ() + 3) return c.getNoiseBiome(qx, 15, qz);
            return section.getNoiseBiome(qx & 3, qy & 3, qz & 3);
          },
          climate,
          x0 >> 2,
          y >> 2,
          z0 >> 2);
    }
  }
}
