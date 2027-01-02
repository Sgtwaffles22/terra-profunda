package terra;

import com.mojang.datafixers.util.Either;
import java.util.Optional;
import java.util.function.IntBinaryOperator;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/** Check surface starts before registration. Only independent village leaves can be omitted. */
final class SurfaceFoundations {
  private SurfaceFoundations() {}

  static Optional<GenerationStub> check(
      Structure structure, GenerationContext ctx, GenerationStub stub, Strata source) {
    if (!source.refined
        || structure.step() != GenerationStep.Decoration.SURFACE_STRUCTURES
        || stub.position().getY() < 48) return Optional.of(stub);
    var builder = stub.getPiecesBuilder();
    var pieces = builder.build().pieces();
    if (pieces.isEmpty()) return Optional.empty();
    boolean village =
        ctx.registryAccess()
            .registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
            .wrapAsHolder(structure)
            .is(net.minecraft.tags.StructureTags.VILLAGE);
    var survey = source.polished ? new FoundationSurvey(ctx, source) : null;
    java.util.Set<StructurePiece> unsafe = new java.util.HashSet<>();
    for (var piece : pieces) {
      var box = piece.getBoundingBox();
      // Roads conform to the terrain. Small decorations and underground
      // basements do not describe a building's foundation.
      if (box.getXSpan() < 4 || box.getZSpan() < 4 || box.getYSpan() < 4 || box.maxY() < 48)
        continue;
      if (piece instanceof PoolElementStructurePiece pool
          && pool.getElement().getProjection() == StructureTemplatePool.Projection.TERRAIN_MATCHING)
        continue;
      if (survey == null ? supported(ctx, source, box) : survey.supported(piece, village)) continue;
      // An unsafe end house may own small decorations. Only omit it
      // if every other junction terminates there, never across a street.
      if (!village
          || piece == pieces.getFirst()
          || !(piece instanceof PoolElementStructurePiece house)
          || !(house.getJunctions().size() == 1
              || source.polished && accessories(house, pieces, unsafe))) return Optional.empty();
      unsafe.add(piece);
    }
    if (!unsafe.isEmpty()) {
      builder.clear();
      for (var piece : pieces) if (!unsafe.contains(piece)) builder.addPiece(piece);
    }
    // Some starts use a lazy random assembler. Reuse exactly the pieces inspected above.
    return Optional.of(new GenerationStub(stub.position(), Either.right(builder)));
  }

  // The first junction of a non-root jigsaw piece leads to its parent.
  // A reciprocal terminal marker is safe only if its footprint is wholly
  // inside the house. Ambiguous connections leave the whole site ineligible.
  private static boolean accessories(
      PoolElementStructurePiece house,
      java.util.List<StructurePiece> pieces,
      java.util.Set<StructurePiece> unsafe) {
    var links = house.getJunctions();
    if (links.size() < 2) return false;
    var box = house.getBoundingBox();
    for (int i = 1; i < links.size(); i++) {
      var link = links.get(i);
      if (link.getDestProjection() != StructureTemplatePool.Projection.RIGID) return false;
      PoolElementStructurePiece found = null;
      for (var child : pieces) {
        if (child == pieces.getFirst()
            || child == house
            || !(child instanceof PoolElementStructurePiece marker)
            || marker.getJunctions().size() != 1
            || marker.getElement().getProjection() != StructureTemplatePool.Projection.RIGID)
          continue;
        var b = marker.getBoundingBox();
        if (b.getXSpan() > 3
            || b.getZSpan() > 3
            || b.getYSpan() > 4
            || b.minX() < box.minX()
            || b.maxX() > box.maxX()
            || b.minZ() < box.minZ()
            || b.maxZ() > box.maxZ()
            || link.getSourceX() < b.minX()
            || link.getSourceX() > b.maxX()
            || link.getSourceZ() < b.minZ()
            || link.getSourceZ() > b.maxZ()) continue;
        var back = marker.getJunctions().getFirst();
        if (back.getDeltaY() != -link.getDeltaY()
            || Math.abs(back.getSourceX() - link.getSourceX())
                    + Math.abs(back.getSourceZ() - link.getSourceZ())
                > 1) continue;
        if (found != null) return false;
        found = marker;
      }
      if (found == null || !unsafe.add(found)) return false;
    }
    return true;
  }

  private static boolean supported(GenerationContext ctx, Strata source, BoundingBox box) {
    var center = box.getCenter();
    int anchor = height(ctx, source, ctx.heightAccessor(), center.getX(), center.getZ());
    // Only heights within eight blocks of the center can pass. Sample a
    // cell-aligned band around it. A clipped high or low result fails the
    // same relief check, without scanning from build height at every point.
    if (anchor < 48) return false;
    var band = LevelHeightAccessor.create((anchor - 16) & ~7, 40);
    return fits(
        box,
        (x, z) ->
            x == center.getX() && z == center.getZ() ? anchor : height(ctx, source, band, x, z));
  }

  static int height(
      GenerationContext ctx, Strata source, LevelHeightAccessor bounds, int x, int z) {
    if (source.ascension && source.mountains.settings != null) {
      int peak = source.mountains.profile(ctx.randomState().sampler(), x, z).bed();
      if (peak >= 320) return peak;
      // The native generator has no cells above Y 319. Treat a drop below the
      // clipped band as a failing grade instead of querying an empty noise span.
      if (bounds.getMinBuildHeight() >= 320) return peak;
    }
    int y =
        ctx.chunkGenerator()
                .getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, bounds, ctx.randomState())
            - 1;
    var climate = ctx.randomState().sampler();
    // The clipped native noise query misses the raised terrain in a narrow grade band.
    if (source.ascension) {
      var p = ctx.chunkGenerator() instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator gen
          ? source.mountains.terrainProfile(gen, ctx.randomState(), x, z)
          : source.mountains.profile(climate, x, z);
      if (p.surface() > 63) y = Math.max(y, p.bed());
    }
    if (y <= 62 && source.getNoiseBiome(x >> 2, 15, z >> 2, climate).is(BiomeTags.IS_OCEAN))
      y = Math.min(y, HadalOcean.seabed(climate, x, z, source));
    return y;
  }

  static boolean fits(BoundingBox box, IntBinaryOperator ground) {
    int x0 = box.minX() - 1, x1 = box.maxX() + 1;
    int z0 = box.minZ() - 1, z1 = box.maxZ() + 1;
    int low = ground.applyAsInt(box.getCenter().getX(), box.getCenter().getZ());
    int high = low;
    int step = Math.max(4, Math.max(x1 - x0, z1 - z0) / 8);
    for (int x = x0; ; x = Math.min(x1, x + step)) {
      for (int z = z0; ; z = Math.min(z1, z + step)) {
        int y = ground.applyAsInt(x, z);
        low = Math.min(low, y);
        high = Math.max(high, y);
        if (high - low > 8) return false;
        if (z == z1) break;
      }
      if (x == x1) break;
    }
    return true;
  }
}
