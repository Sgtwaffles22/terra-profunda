package descent;

import static net.minecraft.commands.Commands.literal;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class LocateCommand {
  private LocateCommand() {}

  public static void register(RegisterCommandsEvent event) {
    event
        .getDispatcher()
        .register(
            literal("descent")
                .requires(source -> source.hasPermission(2))
                .then(
                    literal("locate")
                        .then(
                            literal("fortress")
                                .executes(c -> find(c.getSource(), BuiltinStructures.FORTRESS)))
                        .then(
                            literal("bastion")
                                .executes(
                                    c -> find(c.getSource(), BuiltinStructures.BASTION_REMNANT)))));
  }

  private static int find(CommandSourceStack source, ResourceKey<Structure> key) {
    var level = source.getLevel();
    if (!Gates.active(level) || !level.structureManager().shouldGenerateStructures()) {
      source.sendFailure(
          Component.literal(
              "Use this command in The Long Descent Overworld with structures enabled."));
      return 0;
    }
    var target = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(key);
    var result =
        level
            .getChunkSource()
            .getGenerator()
            .findNearestMapStructure(
                level,
                HolderSet.direct(target),
                BlockPos.containing(source.getPosition()),
                16,
                false);
    if (result != null) {
      // Random spread returns a horizontal chunk position. Read the saved start for Y.
      var pos = new ChunkPos(result.getFirst());
      var chunk = level.getChunk(pos.x, pos.z, ChunkStatus.STRUCTURE_STARTS, true);
      var start = chunk.getStartForStructure(target.value());
      if (start != null && start.isValid()) {
        var anchor = start.getPieces().getFirst().getBoundingBox().getCenter();
        String name = key == BuiltinStructures.FORTRESS ? "Nether Fortress" : "Bastion Remnant";
        source.sendSuccess(
            () -> Component.literal(name + " near [" + anchor.toShortString() + "]"), false);
        return 1;
      }
    }
    source.sendFailure(Component.literal("No matching structure found nearby."));
    return 0;
  }
}
