package testmod;

import static testmod.Probe.require;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.pieces.*;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressPieces;

final class ComplexProbe {
  static void check(ServerLevel l) {
    require(l.structureManager().shouldGenerateStructures(), "structures disabled");
    var registry = l.registryAccess().registryOrThrow(Registries.STRUCTURE);
    var f = registry.getHolderOrThrow(BuiltinStructures.FORTRESS);
    var b = registry.getHolderOrThrow(BuiltinStructures.BASTION_REMNANT);
    var generator = l.getChunkSource().getGenerator();
    for (var target : List.of(f, b)) {
      var found =
          generator.findNearestMapStructure(l, HolderSet.direct(target), BlockPos.ZERO, 8, false);
      require(found != null, "locate failed for " + target.key());
      System.out.println("PROBE locate " + target.key().location() + " " + found.getFirst());
    }
    var sender = l.getServer().createCommandSourceStack().withLevel(l).withPermission(2);
    var dispatcher = l.getServer().getCommands().getDispatcher();
    try {
      require(dispatcher.execute("descent locate fortress", sender) == 1, "fortress command");
      require(dispatcher.execute("descent locate bastion", sender) == 1, "bastion command");
    } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
      throw new AssertionError(e);
    }
    var complexes =
        l.registryAccess()
            .registryOrThrow(Registries.STRUCTURE_SET)
            .getOrThrow(BuiltinStructureSets.NETHER_COMPLEXES);
    var grid = (RandomSpreadStructurePlacement) complexes.placement();
    var ctx = StructurePieceSerializationContext.fromLevel(l);
    int forts = 0, bastions = 0;
    var chambers = new LinkedHashSet<ChunkPos>();
    var chests = new LinkedHashSet<ChunkPos>();
    var ruins = new LinkedHashSet<ChunkPos>();
    for (int x = -2; x <= 2; x++)
      for (int z = -2; z <= 2; z++) {
        var pos =
            grid.getPotentialStructureChunk(l.getSeed(), x * grid.spacing(), z * grid.spacing());
        var chunk = l.getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true);
        var fort = chunk.getStartForStructure(f.value());
        var bastion = chunk.getStartForStructure(b.value());
        boolean isFort = fort != null && fort.isValid();
        require(
            isFort != (bastion != null && bastion.isValid()),
            "missing or duplicate complex at " + pos);
        var start = isFort ? fort : bastion;
        var bounds = start.getBoundingBox();
        require(
            bounds.maxY() < descent.Depth.netherTop(l) && bounds.minY() > -1952,
            "out of bounds " + bounds);
        require(start.getPieces().size() > 1, "truncated complex");
        if (isFort) {
          forts++;
          for (var piece : start.getPieces()) {
            if (piece instanceof NetherFortressPieces.MonsterThrone)
              piece.getBoundingBox().intersectingChunks().forEach(chambers::add);
            if (piece.createTag(ctx).getBoolean("Chest"))
              piece.getBoundingBox().intersectingChunks().forEach(chests::add);
          }
        } else {
          bastions++;
          if (ruins.isEmpty()) {
            ruins.add(pos);
            for (var piece : start.getPieces())
              piece.getBoundingBox().intersectingChunks().forEach(ruins::add);
          }
        }
      }
    System.out.println("PROBE vanilla starts " + forts + " fortresses " + bastions + " bastions");
    require(forts > 0 && bastions > 0, "missing complex type");
    checkBlock(l, chambers, "minecraft:blaze", f.value());
    checkBlock(l, chests, "minecraft:chests/nether_bridge", f.value());
    checkBlock(l, ruins, "minecraft:chests/bastion_", b.value());
    var pig = net.minecraft.world.entity.EntityType.PIGLIN_BRUTE.create(l);
    pig.setPos(5, descent.Depth.netherTop(l) - 80, 5);
    require(!pig.isConverting(), "bastion guard converting");
    pig.setPos(5, 65, 5);
    require(pig.isConverting(), "surface rules changed");
  }

  static void checkBlock(ServerLevel l, Set<ChunkPos> candidates, String expected, Structure type) {
    for (ChunkPos pos : candidates) {
      var chunk = l.getChunk(pos.x, pos.z);
      for (var block : chunk.getBlockEntitiesPos()) {
        if (block.getY() >= descent.Depth.netherTop(l)) continue;
        var tag = chunk.getBlockEntityNbtForSaving(block, l.registryAccess());
        if (tag == null) continue;
        var id = tag.getString("LootTable");
        if (id.isEmpty()) id = tag.getCompound("SpawnData").getCompound("entity").getString("id");
        if (id.startsWith(expected)
            && l.structureManager().getStructureWithPieceAt(block, type).isValid()) {
          System.out.println("PROBE verified " + id + " at " + block);
          return;
        }
      }
    }
    throw new AssertionError("missing " + expected);
  }
}
