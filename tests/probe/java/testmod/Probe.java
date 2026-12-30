package testmod;

import com.mojang.authlib.GameProfile;
import descent.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.util.FakePlayer;

@Mod("descentprobe")
public class Probe {
  public Probe(IEventBus bus) {}

  public static void main(String[] args) throws Exception {
    net.minecraft.SharedConstants.tryDetectVersion();
    Bootstrap.bootStrap();
    Bootstrap.validate();
    net.neoforged.neoforge.server.loading.ServerModLoader.load();
    var save =
        LevelStorageSource.createDefault(Files.createTempDirectory(Path.of("."), "probe"))
            .createAccess("test");
    var packs = ServerPacksSource.createPackRepository(save);
    var tests = List.of(new TestFunction("probe", "probe", "probe", 20, 0, true, h -> h.succeed()));
    MinecraftServer.spin(t -> GameTestServer.create(t, save, packs, tests, BlockPos.ZERO));
  }

  static void require(boolean ok, String msg) {
    if (!ok) throw new AssertionError(msg);
  }

  // NeoForge's fake player advancement tracker rejects every award.
  // Keep the in-memory connection and use the normal ServerPlayer tracker.
  static final class TestPlayer extends FakePlayer {
    TestPlayer(ServerLevel level, GameProfile profile) {
      super(level, profile);
    }

    @Override
    public boolean isFakePlayer() {
      return false;
    }
  }

  public static void run(ServerLevel l) throws Exception {
    require(Gates.active(l) && l.getMaxBuildHeight() == 320, "preset");
    for (var registry : List.<Registry<?>>of(
        BuiltInRegistries.BLOCK, BuiltInRegistries.ITEM, BuiltInRegistries.CREATIVE_MODE_TAB)) {
      for (var id : registry.keySet())
        require(!id.getNamespace().equals("descent"), "unexpected terrain-only registration " + id);
    }
    System.out.println("PROBE no custom blocks, items or creative tabs");
    if (Boolean.getBoolean("descentprobe.islandRegression")
        || Boolean.getBoolean("descentprobe.pocketRegression")
        || Boolean.getBoolean("descentprobe.ruinRegression")) {
      if (Boolean.getBoolean("descentprobe.islandRegression")) IslandProbe.check(l);
      if (Boolean.getBoolean("descentprobe.pocketRegression")) ShelfProbe.check(l);
      if (Boolean.getBoolean("descentprobe.ruinRegression")) WreckSurvey.steep(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.openings")) {
      OpeningProbe.run(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.perf")) {
      PerfProbe.run(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.ores")) {
      OreProbe.check(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.outposts")) {
      OutpostProbe.check(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.biomes")) {
      BiomeProbe.check(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.faults")) {
      FaultProbe.check(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.runtime")) {
      DiveColumnProbe.run(l);
      IceMaskProbe.run(l);
      VerticalProbe.run(l);
      LightProbe.run(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.hadal")) {
      HadalProbe.check(l);
      return;
    }
    require(l.getMinBuildHeight() == -2000, "classic depth");
    StorageProbe.check(l);
    ComplexProbe.check(l);
  }
}
