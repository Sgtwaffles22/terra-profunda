package testmod;

import static testmod.Probe.require;

import descent.FeatureBridge;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class FeatureProbe extends Feature<NoneFeatureConfiguration> {
  private static final Map<String, AtomicInteger> calls = new ConcurrentHashMap<>();
  private static final Set<ChunkPos> once = ConcurrentHashMap.newKeySet();
  private final String name;

  private FeatureProbe(String name) {
    super(NoneFeatureConfiguration.CODEC);
    this.name = name;
  }

  static void register(IEventBus bus) {
    var features = DeferredRegister.create(BuiltInRegistries.FEATURE, "descentprobe");
    for (String name :
        List.of("cave_plant", "auto", "manual", "tagged", "excluded", "shared", "disabled"))
      features.register(name, () -> new FeatureProbe(name));
    features.register(bus);
  }

  @Override
  public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
    var pos = context.origin();
    var world = context.level();
    calls.computeIfAbsent(name, k -> new AtomicInteger()).incrementAndGet();
    if (name.equals("cave_plant")) {
      require(pos.getY() >= -990 && pos.getY() <= -76, "cave placement " + pos);
      require(
          !world.setBlock(pos.atY(-1000), Blocks.PINK_CONCRETE.defaultBlockState(), 2),
          "cave crossed into Nether");
      return false;
    }
    if (name.equals("shared")) {
      require(pos.getY() == 90, "shared surface feature redirected");
      return false;
    }
    require(pos.getY() < -1000 && pos.getY() >= -2026, "unadapted feature " + name + " " + pos);
    if (name.equals("auto"))
      require(once.add(new ChunkPos(pos)), "duplicate native placement " + pos);
    if (name.equals("manual")) {
      require(pos.getY() >= -1610 && pos.getY() <= -1350, "wrong manual depth");
      require(
          world
              .getBiome(pos)
              .unwrapKey()
              .orElseThrow()
              .location()
              .toString()
              .equals("descent:soul_catacombs"),
          "wrong target");
      require(
          world.getBlockState(pos).isAir() && world.getBlockState(pos.above()).isSolid(),
          "wrong ceiling");
      require(
          !world.setBlock(pos.atY(-1320), Blocks.PINK_CONCRETE.defaultBlockState(), 2),
          "crossed configured edge");
      require(
          !world.setBlock(pos.atY(-999), Blocks.PINK_CONCRETE.defaultBlockState(), 2),
          "escaped Nether");
      return world.setBlock(pos, Blocks.PINK_CONCRETE.defaultBlockState(), 2);
    }
    return false;
  }

  static void check(ServerLevel level) {
    var registry = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
    var gen = level.getChunkSource().getGenerator();
    var create = registry.get(ResourceLocation.parse("create:striated_ores_nether"));
    if (create != null) require(!FeatureBridge.managed(gen, create), "Create ore intercepted");
    if (!Boolean.getBoolean("descentprobe.features")) return;
    System.out.println("PROBE feature calls " + calls);
    for (String name : List.of("cave_plant", "auto", "manual", "tagged", "shared"))
      require(calls.containsKey(name), "missing " + name);
    for (String name : List.of("disabled", "excluded"))
      require(!calls.containsKey(name), "unexpected " + name);
    int found = 0;
    for (int x = -1; x <= 1; x++)
      for (int z = -1; z <= 1; z++) {
        var c = level.getChunk(x, z);
        for (int dx = 0; dx < 16; dx++)
          for (int dz = 0; dz < 16; dz++)
            for (int y = c.getMinBuildHeight(); y <= 319; y++)
              if (c.getSection(c.getSectionIndex(y))
                  .getBlockState(dx, y & 15, dz)
                  .is(Blocks.PINK_CONCRETE)) {
                require(y >= -1610 && y <= -1350, "out-of-bounds marker");
                found++;
              }
      }
    require(found > 0, "missing saved ceiling markers");
    System.out.println("PROBE ceiling markers " + found);
  }
}
