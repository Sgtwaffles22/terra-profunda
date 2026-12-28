package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

final class StructureProbe {
  static void check(ServerLevel level) {
    var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var source = (Strata) level.getChunkSource().getGenerator().getBiomeSource();
    var all = new TreeSet<String>();
    if (ModulesProbe.has("inhabitants"))
      for (String n : List.of("miners_rest", "lost_depot")) {
        var id = ResourceLocation.parse("descent:" + n);
        var type = registry.get(id);
        var placement =
            (RandomSpreadStructurePlacement)
                level
                    .registryAccess()
                    .registryOrThrow(Registries.STRUCTURE_SET)
                    .get(id)
                    .placement();
        boolean found = false;
        for (int i = 0; i < 12 && !found; i++) {
          var pos =
              placement.getPotentialStructureChunk(level.getSeed(), i * placement.spacing(), 0);
          var start =
              level
                  .getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true)
                  .getStartForStructure(type);
          if (start == null || !start.isValid()) continue;
          var ctx = StructurePieceSerializationContext.fromLevel(level);
          var saved =
              StructureStart.loadStaticStart(ctx, start.createTag(ctx, pos), level.getSeed());
          require(
              saved != null && saved.getBoundingBox().equals(start.getBoundingBox()), "lost hall");
          var box = start.getBoundingBox();
          var chest = new BlockPos(box.minX() + 11, box.minY() + 3, box.minZ() + 5);
          var chunk = level.getChunk(pos.x, pos.z);
          require(
              chunk.getBlockState(chest).is(net.minecraft.world.level.block.Blocks.CHEST),
              "missing chest " + n);
          require(
              chunk
                      .getBlockState(chest.offset(-7, 0, -2))
                      .is(
                          n.equals("miners_rest")
                              ? net.minecraft.world.level.block.Blocks.STONECUTTER
                              : net.minecraft.world.level.block.Blocks.SOUL_LANTERN)
                  || n.equals("lost_depot")
                      && chunk
                          .getBlockState(chest.offset(-7, 0, -1))
                          .is(net.minecraft.world.level.block.Blocks.SOUL_LANTERN),
              "missing room details");
          found = true;
          System.out.println("PROBE expedition " + n + " " + box);
        }
        require(found, "no " + n);
      }
    for (var s : registry) {
      var rule = source.rule(s);
      if (rule == null) continue;
      require(!rule.id().getNamespace().equals("minecraft"), "vanilla structure intercepted");
      all.add(rule.id().toString());
    }
    require(
        !all.contains("repurposed_structures:fortress_jungle"), "surface structure intercepted");
    if (registry.containsKey(ResourceLocation.parse("nova_structures:nether_keep"))) {
      require(all.contains("nova_structures:nether_keep"), "nether keep undiscovered");
      checkSet(level, source, "nova_structures:nether_structures", true);
    }
    if (registry.containsKey(ResourceLocation.parse("repurposed_structures:mineshaft_nether"))) {
      require(all.contains("repurposed_structures:mineshaft_nether"), "mineshaft undiscovered");
      checkSet(level, source, "repurposed_structures:mineshafts_nether", false);
    }
    if (registry.containsKey(ResourceLocation.parse("descentprobe:keep"))) {
      require(
          all.contains("descentprobe:automatic")
              && all.contains("descentprobe:keep")
              && !all.contains("descentprobe:excluded")
              && !all.contains("descentprobe:surface"),
          "fixture selection");
      var rule = source.rule(registry.get(ResourceLocation.parse("descentprobe:keep")));
      require(rule.minY() == -1550 && rule.maxY() == -1300, "manual range");
      checkSet(level, source, "descentprobe:keep", true);
      require(all.contains("descentprobe:vault"), "cave structure discovery");
      checkSet(level, source, "descentprobe:vault", false);
      for (String id : List.of("descentprobe:excluded", "descentprobe:off")) {
        var key = ResourceLocation.parse(id);
        var set = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(key);
        var grid = (RandomSpreadStructurePlacement) set.placement();
        var pos = grid.getPotentialStructureChunk(level.getSeed(), 0, 0);
        var start =
            level
                .getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true)
                .getStartForStructure(registry.get(key));
        require(start == null || !start.isValid(), "disabled structure generated " + id);
      }
    }
    System.out.println("PROBE imported structure types " + all.size());
  }

  private static void checkSet(ServerLevel level, Strata source, String name, boolean locate) {
    var set =
        level
            .registryAccess()
            .registryOrThrow(Registries.STRUCTURE_SET)
            .get(ResourceLocation.parse(name));
    var grid = (RandomSpreadStructurePlacement) set.placement();
    var state = level.getChunkSource().getGeneratorState();
    int checked = 0;
    int candidates = 0;
    for (int radius = 0; radius <= 80; radius++)
      for (int x = -radius; x <= radius; x++)
        for (int z = -radius; z <= radius; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
          var pos =
              grid.getPotentialStructureChunk(
                  level.getSeed(), x * grid.spacing(), z * grid.spacing());
          if (!grid.isStructureChunk(state, pos.x, pos.z)) continue;
          require(++candidates <= 120, "no compatible sites found in " + name);
          var c = level.getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true);
          for (var entry : set.structures()) {
            var s = entry.structure().value();
            var start = c.getStartForStructure(s);
            if (start == null || !start.isValid()) continue;
            var rule = source.rule(s);
            require(rule != null, "unexpected structure");
            var box = start.getBoundingBox();
            require(
                box.minY() >= rule.minY() && box.maxY() <= rule.maxY(),
                "outside depth range " + box);
            var context = StructurePieceSerializationContext.fromLevel(level);
            var saved =
                StructureStart.loadStaticStart(
                    context, start.createTag(context, pos), level.getSeed());
            require(
                saved != null
                    && saved.isValid()
                    && saved.getBoundingBox().equals(box)
                    && saved.getPieces().size() == start.getPieces().size(),
                "structure serialization failed for " + rule.id());
            for (var p : saved.getPieces()) {
              if (p instanceof PoolElementStructurePiece pool) {
                require(pool.getPosition().getY() < -1000, "unmoved template");
                for (var j : pool.getJunctions())
                  require(j.getSourceGroundY() < -1000, "unmoved junction");
              }
            }
            if (checked++ == 0) {
              System.out.println(
                  "PROBE deep structure "
                      + rule.id()
                      + " "
                      + pos
                      + " "
                      + box
                      + " pieces "
                      + start.getPieces().size());
              if (locate) {
                var sender =
                    level
                        .getServer()
                        .createCommandSourceStack()
                        .withLevel(level)
                        .withPermission(2)
                        .withPosition(pos.getMiddleBlockPosition(0).getCenter());
                try {
                  require(
                      level
                              .getServer()
                              .getCommands()
                              .getDispatcher()
                              .execute("descent locate " + rule.id(), sender)
                          == 1,
                      "modded locate failed");
                } catch (Exception ex) {
                  throw new AssertionError(ex);
                }
              }
              verifyBlocks(level, start);
            }
            if (checked >= 3) return;
          }
        }
    throw new AssertionError("missing starts for " + name + " found " + checked);
  }

  private static void verifyBlocks(ServerLevel level, StructureStart start) {
    var piece = start.getPieces().getFirst();
    var center = piece.getBoundingBox().getCenter();
    var cp = new ChunkPos(center);
    var c = level.getChunk(cp.x, cp.z);
    var blocks = new TreeSet<String>();
    var pos = new BlockPos.MutableBlockPos();
    for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++)
      for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++)
        for (int y = start.getBoundingBox().minY(); y <= start.getBoundingBox().maxY(); y++) {
          pos.set(x, y, z);
          if (!start.getBoundingBox().isInside(pos)) continue;
          var block = c.getBlockState(pos).getBlock();
          String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
          if (id.contains("brick")
              || id.contains("planks")
              || id.contains("rail")
              || id.contains("fence")
              || id.contains("stairs")
              || id.equals("chest")
              || id.equals("spawner")
              || id.contains("slab")
              || id.contains("wall")) {
            if (level
                .structureManager()
                .getStructureWithPieceAt(pos, start.getStructure())
                .isValid()) blocks.add(id);
          }
        }
    System.out.println("PROBE imported building blocks " + blocks);
    require(!blocks.isEmpty(), "missing actual generated structure blocks");
  }
}
