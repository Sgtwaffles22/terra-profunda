package testmod;

import com.mojang.authlib.GameProfile;
import descent.*;
import descent.creatures.*;
import descent.exploration.*;
import descent.industry.*;
import descent.inhabitants.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("descentprobe")
public class Probe {
  public Probe(IEventBus bus) {
    if (Boolean.getBoolean("descentprobe.features")) FeatureProbe.register(bus);
    if (Boolean.getBoolean("descentprobe.mobs")) {
      var entities = DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, "descentprobe");
      var zombie =
          entities.register(
              "cavern_zombie",
              () ->
                  EntityType.Builder.<Zombie>of(Zombie::new, MobCategory.MONSTER)
                      .sized(0.6f, 1.95f)
                      .build("descentprobe:cavern_zombie"));
      entities.register(bus);
      bus.addListener(
          (EntityAttributeCreationEvent event) ->
              event.put(zombie.get(), Zombie.createAttributes().build()));
    }
  }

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

  public static void run(ServerLevel l) {
    require(Gates.active(l) && l.getMaxBuildHeight() == 320, "wrong preset");
    if (Boolean.getBoolean("descentprobe.migrate")) {
      MigrationProbe.run(l, Boolean.getBoolean("descentprobe.capture"));
      return;
    }
    if (Boolean.getBoolean("descentprobe.runtime")) {
      RuntimeBenchmark.run(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.benchmark")) {
      GenerationBenchmark.run(l);
      return;
    }
    if (Boolean.getBoolean("descentprobe.hadal")) {
      if (System.getProperty("descentprobe.terrain") != null) AdvancedProbe.test(l);
      else if (Boolean.getBoolean("descentprobe.survey")) OceanSurvey.run(l);
      else HadalProbe.check(l);
      return;
    }
    ModulesProbe.check(l);
    CreativeProbe.check(l);
    if (ModulesProbe.has("exploration")) GuideProbe.check(l);
    DimensionProbe.check(l);
    StorageProbe.check(l);
    ReefProbe.check(l);
    BiomeProbe.check(l);
    FeatureProbe.check(l);
    ComplexProbe.check(l);
    StructureProbe.check(l);
    MobProbe.check(l);
    var player = new TestPlayer(l, new GameProfile(UUID.randomUUID(), "Miner"));
    var friend = new TestPlayer(l, new GameProfile(UUID.randomUUID(), "Guest"));
    int[] ores = new int[6];
    int zinc = 0, air = 0;
    Set<String> biomes = new HashSet<>();
    for (int y : new int[] {-100, -400, -850, -1200, -1500, -1810}) {
      String biome =
          l.getBiome(new BlockPos(8, y, 8)).unwrapKey().orElseThrow().location().toString();
      if (y > -1000)
        require(
            !l.getBiome(new BlockPos(8, y, 8)).is(net.minecraft.tags.BiomeTags.IS_NETHER), biome);
      var mobList =
          l.getBiome(new BlockPos(8, y, 8))
              .value()
              .getMobSettings()
              .getMobs(net.minecraft.world.entity.MobCategory.MONSTER)
              .unwrap();
      require(!mobList.isEmpty(), "empty creature pool in " + biome);
      var mob = net.minecraft.world.entity.EntityType.ZOMBIE.create(l);
      mob.setPos(8, y, 8);
      double before = mob.getMaxHealth();
      net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
          new net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent(
              mob,
              l,
              8,
              y,
              8,
              l.getCurrentDifficultyAt(mob.blockPosition()),
              net.minecraft.world.entity.MobSpawnType.NATURAL,
              null,
              null));
      require(
          Math.abs(
                  mob.getMaxHealth() / before
                      - (ModulesProbe.has("creatures") ? 1.1 + 0.09 * Strata.band(y) : 1.0))
              < 0.01,
          "wrong health in " + biome);
      biomes.add(biome);
    }

    System.out.println("PROBE biomes " + biomes);
    for (int cx = 0; cx < 2; cx++)
      for (int cz = 0; cz < 2; cz++) {
        var chunk = l.getChunk(cx, cz);
        for (int y = l.getMinBuildHeight(); y <= -59; y++)
          for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) {
              var state = chunk.getSection(chunk.getSectionIndex(y)).getBlockState(x, y & 15, z);
              Block b = state.getBlock();
              if (y == l.getMinBuildHeight()) require(b == Blocks.BEDROCK, "floor hole");
              if (y >= -65) require(b != Blocks.BEDROCK, "old bedrock");
              if (state.isAir()) {
                air++;
                continue;
              }
              if (y >= -64) continue;
              if (b == Descent.ore(Strata.band(y))) ores[Strata.band(y)]++;
              if (BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals("create")
                  && BuiltInRegistries.BLOCK.getKey(b).getPath().endsWith("zinc_ore")) {
                require(y > -1000, "unexpected deep zinc");
                zinc++;
              }
            }
      }
    System.out.println(
        "PROBE ore counts " + Arrays.toString(ores) + " zinc " + zinc + " air " + air);
    require(air > 10000, "no caverns");
    if (net.neoforged.fml.ModList.get().isLoaded("create")) require(zinc > 0, "no Create zinc");
    for (int i = 0; i < 6; i++) {
      require(ores[i] > 0, "missing ore " + i);
      var state = Descent.ore(i).defaultBlockState();
      var drops =
          Block.getDrops(state, l, BlockPos.ZERO, null, player, new ItemStack(Items.IRON_PICKAXE));
      System.out.println("PROBE " + state + " -> " + drops);
      require(
          !drops.isEmpty()
              && BuiltInRegistries.ITEM
                  .getKey(drops.getFirst().getItem())
                  .getPath()
                  .endsWith("_shard"),
          "no shard");
    }
    BlockPos origin = new BlockPos(8, 202, 8);
    var portal = (NetherPortalBlock) Blocks.NETHER_PORTAL;
    for (int x = -1; x <= 2; x++)
      for (int y = -1; y <= 3; y++)
        if (x == -1 || x == 2 || y == -1 || y == 3)
          l.setBlock(origin.offset(x, y, 0), Blocks.OBSIDIAN.defaultBlockState(), 2);
    var shape =
        net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(
            l, origin, Direction.Axis.X);
    require(shape.isPresent(), "cannot light the test portal");
    shape.get().createPortalBlocks();
    require(l.getBlockState(origin).getBlock() == portal, "test portal failed to light");
    player.setPos(8, -999, 8);
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
        new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
    require(
        !Gates.unlocked(player) && portal.getPortalDestination(l, player, origin) == null,
        "early portal");
    player.setPos(8, -1000, 8);
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
        new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(player));
    System.out.println(
        "PROBE state y "
            + player.getY()
            + " alive "
            + player.isAlive()
            + " spectator "
            + player.isSpectator()
            + " active "
            + Gates.active(player.serverLevel()));
    for (String key :
        List.of("minecraft:story/enter_the_nether", "minecraft:nether/root", "descent:below")) {
      var a =
          l.getServer().getAdvancements().get(net.minecraft.resources.ResourceLocation.parse(key));
      System.out.println(
          "PROBE "
              + key
              + " "
              + (a == null ? "absent" : player.getAdvancements().getOrStartProgress(a)));
    }
    require(Gates.unlocked(player), "no advancement");
    require(
        !Gates.unlocked(friend) && portal.getPortalDestination(l, friend, origin) == null,
        "shared unlock");
    DimensionProbe.crossings(player, friend);
    var down = portal.getPortalDestination(l, player, origin);

    require(down != null && down.newLevel() == l && down.pos().y < -1000, "wrong descent");
    var dest = BlockPos.containing(down.pos());
    require(l.getBlockState(dest).getBlock() == portal, "missing exit frame");
    var other = portal.getPortalDestination(l, player, origin.offset(1, 2, 0));
    require(other != null && other.pos().equals(down.pos()), "different exits for one frame");
    var up = portal.getPortalDestination(l, player, dest.offset(1, 1, 0));
    require(up != null && up.newLevel() == l && up.pos().y == 202, "wrong return");
    System.out.println(
        "PROBE gates locked -999, open -1000, guest locked, exits "
            + down.pos()
            + " and "
            + up.pos());
    if (l.getMinBuildHeight() == Depth.BEYOND) {
      var target = origin.offset(5, 0, 0);
      var base = target.atY(-2020);
      for (var frame : List.of(target, base)) {
        for (int x = -1; x <= 2; x++)
          for (int y = -1; y <= 3; y++)
            l.setBlock(
                frame.offset(x, y, 0),
                x == -1 || x == 2 || y == -1 || y == 3
                    ? Blocks.OBSIDIAN.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(),
                2);
        var frameShape =
            net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(
                l, frame, Direction.Axis.X);
        require(frameShape.isPresent(), "cannot light " + frame);
        frameShape.get().createPortalBlocks();
        require(
            l.getBlockState(frame).is(Blocks.NETHER_PORTAL)
                && l.getBlockState(frame.above()).is(Blocks.NETHER_PORTAL),
            "portal blocks " + frame);
      }
      var trip = portal.getPortalDestination(l, player, target);
      require(
          trip != null && trip.newLevel() == l && trip.pos().y == -2020,
          "deep frame ignored " + trip);
      System.out.println("PROBE underground Nether portal linked at -2020");
    }
    if (ModulesProbe.full()) ExpeditionProbe.check(l, friend);
    MechanicsProbe.check(l, friend);
  }
}
