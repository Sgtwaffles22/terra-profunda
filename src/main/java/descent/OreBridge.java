package descent;

import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

/** One immutable snapshot per data reload. No registry scans during chunk generation. */
public final class OreBridge {
  private static final org.slf4j.Logger LOG = LogUtils.getLogger();

  private static final class Settings {
    boolean autoDiscover = true;
    int attemptsPerChunk = 24;
    int veinSize = 5;
    List<String> exclude = new ArrayList<>();
    List<Extra> extra = new ArrayList<>();
  }

  private record Extra(String block, int minY, int maxY, int attempts, int size) {}

  record Rule(
      List<Block> blocks,
      int low,
      int high,
      int attempts,
      int size,
      boolean autoCave,
      boolean automatic) {}

  static volatile List<Rule> rules = List.of();

  private static boolean safe(Block b) {
    var s = b.defaultBlockState();
    return !s.isAir()
        && !s.hasBlockEntity()
        && s.getFluidState().isEmpty()
        && !(b instanceof net.minecraft.world.level.block.FallingBlock);
  }

  private static boolean commonOre(ResourceLocation tag) {
    return ("c".equals(tag.getNamespace()) || "forge".equals(tag.getNamespace()))
        && (tag.getPath().equals("ores") || tag.getPath().startsWith("ores/"));
  }

  public static void reload(TagsUpdatedEvent event) {
    if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
    Path path = FMLPaths.CONFIGDIR.get().resolve("long-descent-ores.json");
    try {
      var gson = new GsonBuilder().setPrettyPrinting().create();
      if (Files.notExists(path))
        Files.writeString(path, gson.toJson(new Settings()), StandardOpenOption.CREATE_NEW);
      var config = gson.fromJson(Files.readString(path), Settings.class);
      List<Rule> next = new ArrayList<>();
      Set<String> skip = new HashSet<>(config.exclude);
      var registry = BuiltInRegistries.BLOCK;
      for (Extra ex : config.extra) {
        var id = ResourceLocation.parse(ex.block);
        skip.add(id.toString());
        if (config.exclude.contains(ex.block)
            || !registry.containsKey(id)
            || !safe(registry.get(id))) {
          LOG.warn("Skipping unavailable, excluded or unsupported ore {}", id);
          continue;
        }
        if (ex.minY < -2026
            || ex.maxY > -65
            || ex.minY > ex.maxY
            || ex.attempts < 0
            || ex.attempts > 256
            || ex.size < 1
            || ex.size > 32) throw new IllegalArgumentException("Invalid ore settings for " + id);
        next.add(
            new Rule(
                List.of(registry.get(id)), ex.minY, ex.maxY, ex.attempts, ex.size, false, false));
      }
      var upper = new ArrayList<Block>();
      var lower = new ArrayList<Block>();
      if (config.autoDiscover) {
        for (var id : registry.keySet().stream().sorted().toList()) {
          if (id.getNamespace().equals("minecraft")
              || id.getNamespace().equals("descent")
              || skip.contains(id.toString())) continue;
          var block = registry.get(id);
          var tags = block.defaultBlockState().getTags().map(t -> t.location()).toList();
          if (tags.stream().noneMatch(OreBridge::commonOre) || !safe(block)) continue;
          boolean nether =
              tags.stream().anyMatch(t -> t.getPath().equals("ores_in_ground/netherrack"))
                  || id.getPath().startsWith("nether_")
                  || id.getPath().startsWith("netherrack_");
          (nether ? lower : upper).add(block);
        }
        int attempts = Math.clamp(config.attemptsPerChunk, 0, 256),
            size = Math.clamp(config.veinSize, 1, 32);
        if (!upper.isEmpty())
          next.add(new Rule(List.copyOf(upper), -999, -65, attempts, size, true, true));
        if (!lower.isEmpty())
          next.add(new Rule(List.copyOf(lower), -2026, -1000, attempts, size, false, true));
      }
      rules = List.copyOf(next);
      LOG.info("Terra Profunda ore pools: {}", rules);
    } catch (Exception e) {
      LOG.error("Cannot read {}. Keeping the last valid ore rules.", path, e);
    }
  }
}
