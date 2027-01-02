package terra;

import static net.minecraft.commands.Commands.literal;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ClickEvent;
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
    var dispatcher = event.getDispatcher();
    var locate = dispatcher.getRoot().getChild("locate");
    var biome = locate == null ? null : locate.getChild("biome");
    var search = literal("locate");
    // Follow the registered biome branch so registry suggestions, tags, search
    // behavior and clickable results match the server's own locate command.
    if (biome != null) {
      search.then(
          literal("biome")
              .requires(source -> locate.canUse(source) && biome.canUse(source))
              .executes(
                  ctx -> {
                    ctx.getSource()
                        .sendSuccess(
                            () ->
                                Component.literal(
                                        "Choose a biome or tag. Click here and press Tab to see"
                                            + " options.")
                                    .withStyle(
                                        style ->
                                            style
                                                .withUnderlined(true)
                                                .withClickEvent(
                                                    new ClickEvent(
                                                        ClickEvent.Action.SUGGEST_COMMAND,
                                                        "/terra locate biome "))),
                            false);
                    return 1;
                  })
              .redirect(biome));
    }
    dispatcher.register(
        literal("terra")
            .requires(source -> source.hasPermission(2))
            .then(
                search
                    .then(
                        literal("fortress")
                            .executes(c -> find(c.getSource(), BuiltinStructures.FORTRESS)))
                    .then(
                        literal("bastion")
                            .executes(c -> find(c.getSource(), BuiltinStructures.BASTION_REMNANT)))
                    .then(
                        Commands.argument("structure", ResourceLocationArgument.id())
                            .suggests(
                                (ctx, builder) -> {
                                  var level = ctx.getSource().getLevel();
                                  if (!(level.getChunkSource().getGenerator().getBiomeSource()
                                      instanceof Strata source)) return builder.buildFuture();
                                  return SharedSuggestionProvider.suggestResource(
                                      level
                                          .registryAccess()
                                          .registryOrThrow(Registries.STRUCTURE)
                                          .holders()
                                          .filter(
                                              h ->
                                                  h.value() instanceof terra.api.Landmark
                                                      || source.rule(h.value()) != null)
                                          .map(h -> h.key().location()),
                                      builder);
                                })
                            .executes(
                                c ->
                                    find(
                                        c.getSource(),
                                        ResourceKey.create(
                                            Registries.STRUCTURE,
                                            ResourceLocationArgument.getId(c, "structure")))))));
  }

  private static int find(CommandSourceStack source, ResourceKey<Structure> key) {
    var level = source.getLevel();
    if (!Gates.active(level) || !level.structureManager().shouldGenerateStructures()) {
      source.sendFailure(
          Component.literal(
              "Use this command in a Terra Profunda Overworld with structures enabled."));
      return 0;
    }
    var target =
        level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(key).orElse(null);
    var strata = (Strata) level.getChunkSource().getGenerator().getBiomeSource();
    if (!strata.integrated
        && (key == BuiltinStructures.FORTRESS || key == BuiltinStructures.BASTION_REMNANT)) {
      source.sendFailure(
          Component.literal("Use /locate structure in the separate Nether for this world."));
      return 0;
    }
    if (target == null
        || (key != BuiltinStructures.FORTRESS
            && key != BuiltinStructures.BASTION_REMNANT
            && !(target.value() instanceof terra.api.Landmark)
            && strata.rule(target.value()) == null)) {
      source.sendFailure(
          Component.literal("Unknown or inactive underground structure " + key.location()));
      return 0;
    }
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
        var box = start.getPieces().getFirst().getBoundingBox();
        var anchor =
            target.value() instanceof terra.api.Landmark landmark
                ? landmark.anchor(box)
                : box.getCenter();
        String name =
            key == BuiltinStructures.FORTRESS
                ? "Nether Fortress"
                : key == BuiltinStructures.BASTION_REMNANT
                    ? "Bastion Remnant"
                    : key.location().toString();
        source.sendSuccess(
            () -> Component.literal(name + " near [" + anchor.toShortString() + "]"), false);
        return 1;
      }
    }
    source.sendFailure(Component.literal("No matching structure found nearby."));
    return 0;
  }
}
