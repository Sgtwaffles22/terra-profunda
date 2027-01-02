package testmod;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Run from the server thread in a fresh Ascension world. */
public final class TerraCommandProbe {
  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
  }

  public static void verify(ServerLevel level) throws Exception {
    var server = level.getServer();
    var dispatcher = server.getCommands().getDispatcher();
    CommandSourceStack source =
        server
            .createCommandSourceStack()
            .withLevel(level)
            .withPosition(new Vec3(0, -512, 0))
            .withPermission(2);
    var root = dispatcher.getRoot().getChild("terra");
    check(
        root != null && root.canUse(source) && !root.canUse(source.withPermission(1)),
        "permissions");
    var locate = root.getChild("locate");
    for (String name : new String[] {"biome", "fortress", "bastion", "structure"})
      check(locate.getChild(name) != null, name);
    check(dispatcher.execute("terra locate biome", source) == 1, "biome help");
    var suggestions =
        dispatcher
            .getCompletionSuggestions(dispatcher.parse("terra locate biome terra:", source))
            .join()
            .getList();
    check(
        suggestions.stream().anyMatch(s -> s.getText().equals("terra:crystal_caverns")),
        "biome suggestions " + suggestions);
    var gen = level.getChunkSource().getGenerator().getBiomeSource();
    String id = null;
    for (int y = -256; y >= -1536; y -= 64) {
      var h = gen.getNoiseBiome(0, y >> 2, 0, level.getChunkSource().randomState().sampler());
      if (h.unwrapKey().orElseThrow().location().getNamespace().equals("terra")) {
        id = h.unwrapKey().orElseThrow().location().toString();
        source = source.withPosition(new Vec3(0, y, 0));
        break;
      }
    }
    check(id != null, "custom biome");
    int expected = dispatcher.execute("locate biome " + id, source);
    int actual = dispatcher.execute("terra locate biome " + id, source);
    check(actual == expected, "search result");
    try {
      dispatcher.execute("terra locate biome terra:unknown_biome", source);
      throw new AssertionError("invalid biome accepted");
    } catch (CommandSyntaxException expectedError) {
    }
    System.out.println(
        "PROBE command permissions, help, suggestions, invalid ID and vanilla match passed for "
            + id
            + " distance="
            + actual
            + " suggestions="
            + suggestions.size());
  }
}
