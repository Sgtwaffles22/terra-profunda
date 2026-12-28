package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.api.NetherRegion;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

final class HadalProbe {
  static void check(ServerLevel l) {
    var gen = l.getChunkSource().getGenerator();
    var climate = l.getChunkSource().randomState().sampler();
    var source = (Strata) gen.getBiomeSource();

    require(
        source.hadal && Depth.hadal(l) && l.getMinBuildHeight() == -2032 && source.top() == -1777,
        "saved preset");
    var codec = net.minecraft.world.level.biome.BiomeSource.CODEC;
    var ops =
        l.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
    var saved = codec.encodeStart(ops, source).getOrThrow();
    var loaded = (Strata) codec.parse(ops, saved).getOrThrow();
    require(loaded.hadal && loaded.integrated == source.integrated, "mode lost in saved generator");
    boolean large = Boolean.getBoolean("descentprobe.large");
    require(
        loaded.oceanShape.equals(source.oceanShape) && source.oceanShape.isPresent() == large,
        "ocean shape lost");
    BlockPos target;
    if (large) target = CoastSurvey.large(l, climate, source);
    else {
      target = new BlockPos(-3264, HadalOcean.floor(climate, -3264, 6912), 6912);
      WreckSurvey.scan(l);
      LandscapeProbe.check(l, source);
      CoastSurvey.scan(l, climate);
    }
    int best = target.getY();
    System.out.println("PROBE predicted trench " + target);
    require(best == HadalOcean.FLOOR, "deepest trench");
    var c = l.getChunkAt(target);
    OceanProbe.check(c);

    int found = 0;
    int dry = 0;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        int floor = c.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        if (floor < -1650) {
          int wx = c.getPos().getMinBlockX() + x, wz = c.getPos().getMinBlockZ() + z;
          require(floor >= HadalOcean.FLOOR, "floor too deep");
          var pos = new BlockPos.MutableBlockPos();
          for (int y = floor + 1; y <= 56; y++)
            if (!c.getFluidState(pos.set(wx, y, wz)).is(FluidTags.WATER))
              if (dry++ < 6)
                System.out.println(
                    "PROBE dry "
                        + pos
                        + " "
                        + c.getBlockState(pos)
                        + " above "
                        + c.getBlockState(pos.above())
                        + " below "
                        + c.getBlockState(pos.below()));
          for (int y = floor; y >= floor - 5; y--)
            require(c.getBlockState(pos.set(wx, y, wz)).isSolid(), "leaking floor " + pos);
          require(l.getBiome(pos.set(wx, -1300, wz)).is(BiomeTags.IS_OCEAN), "ocean biome");
          found++;
        }
      }
    System.out.println("PROBE dry count " + dry);
    System.out.println(
        "PROBE "
            + found
            + " deep ocean columns, measured floor "
            + c.getHeight(Heightmap.Types.OCEAN_FLOOR, target.getX() & 15, target.getZ() & 15));
    require(dry == 0 && found > 0, "trench lost or dry");
    require(
        c.getHeight(Heightmap.Types.OCEAN_FLOOR, target.getX() & 15, target.getZ() & 15) == best,
        "trench depth");
    // Find an actual slope. The center of a trench may be flat across multiple chunks.
    int steepest = 0, sx = 0, sz = 0;
    for (int dx = -4; dx <= 4; dx++)
      for (int dz = -4; dz <= 4; dz++) {
        int x = c.getPos().getMinBlockX() + 16 * dx, z = c.getPos().getMinBlockZ() + 16 * dz;
        int left = HadalOcean.floor(climate, x - 4, z + 8),
            right = HadalOcean.floor(climate, x, z + 8);
        if (Math.max(left, right) < -1000 && Math.abs(left - right) > steepest) {
          steepest = Math.abs(left - right);
          sx = x;
          sz = z;
        }
      }
    require(steepest > 0, "no sloped trench found");
    var side = l.getChunk(sx >> 4, sz >> 4);
    var neighbor = l.getChunk((sx >> 4) - 1, sz >> 4);
    int checked = 0;
    for (int z = 0; z < 16; z++) {
      int a = side.getHeight(Heightmap.Types.OCEAN_FLOOR, 0, z),
          b = neighbor.getHeight(Heightmap.Types.OCEAN_FLOOR, 15, z);
      if (a >= -1000 || b >= -1000) continue;
      int wx = sx, wz = sz + z;
      require(
          a == HadalOcean.seabed(climate, wx, wz, source)
              && b == HadalOcean.seabed(climate, wx - 1, wz, source),
          "seabed interpolation at chunk edge");
      for (int y = Math.min(a, b) + 1; y <= Math.max(a, b); y++) {
        require(
            l.getBlockState(new BlockPos(a > b ? wx : wx - 1, y, wz)).isSolid(),
            "open trench wall");
        require(
            l.getFluidState(new BlockPos(a > b ? wx - 1 : wx, y, wz)).is(FluidTags.WATER),
            "dry trench wall");
        checked++;
      }
    }
    require(checked > 0, "no stepped terrain across edge");
    System.out.println("PROBE sealed " + checked + " blocks along shared trench wall");
    require(
        HadalOcean.overlaps(
            climate,
            target.getX() - 7,
            target.getZ() - 7,
            target.getX() + 7,
            target.getZ() + 7,
            -760),
        "wet refuge accepted");
    StorageProbe.check(l, c);
    var p = GuideProbe.player(l, "Diver");
    var mods = net.neoforged.fml.ModList.get();
    if (mods.isLoaded("descent_inhabitants")) {
      for (int i = 4; i <= 6; i++) {
        if (i == 6 && !mods.isLoaded("descent_exploration")) continue;
        var district = descent.inhabitants.Settlement.locate(l, BlockPos.ZERO, i);
        require(
            district != null && district.getY() < -1777 && district.getY() > -1952,
            "Hadal landmark " + i);
        if (i < 6 && mods.isLoaded("descent_industry"))
          RailProbe.district(l, p, district.west(3).below(), i, mods.isLoaded("create"));
        System.out.println("PROBE Hadal landmark " + i + " " + district);
      }
    }
    var origin = new BlockPos(8, 202, 8);
    var portal =
        (net.minecraft.world.level.block.NetherPortalBlock)
            net.minecraft.world.level.block.Blocks.NETHER_PORTAL;
    l.setBlock(
        origin.below(), net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(), 2);
    l.setBlock(origin, portal.defaultBlockState(), 18);
    l.setBlock(origin.above(), portal.defaultBlockState(), 18);
    boolean separate = Boolean.getBoolean("descentprobe.separate");
    require(
        separate == Depth.separate(l)
            && source.integrated != separate
            && Gates.integrated(l) != separate,
        "mode");
    if (separate) {
      require(
          source.possibleBiomes().stream().noneMatch(h -> h.is(BiomeTags.IS_NETHER)),
          "Nether in Overworld biome pool");
      p.setPos(8, 202, 8);
      var hop = portal.getPortalDestination(l, p, origin);
      require(
          hop != null && hop.newLevel().dimension() == Level.NETHER && !Gates.unlocked(p),
          "vanilla portal failed");
      require(
          NetherRegion.isNether(hop.newLevel(), BlockPos.containing(hop.pos())), "actual Nether");
      System.out.println("PROBE fresh player reached vanilla Nether " + hop.pos());
      for (int y = -68; y >= -2032; y -= 4) {
        var at = new BlockPos(8, y, 8);
        require(
            !source.getNoiseBiome(2, y / 4, 2, climate).is(BiomeTags.IS_NETHER)
                && !l.getBiome(at).is(BiomeTags.IS_NETHER),
            "Nether biome at " + y);
        require(
            !NetherRegion.underground(l, at)
                && !NetherRegion.mechanicsAt(l, at).ultraWarm()
                && NetherRegion.dimensionAt(l, y) == Level.OVERWORLD,
            "hot at " + y);
      }
      for (int y : new int[] {-1000, -1777, -1850, -2010}) {
        var at = new BlockPos(8, y, 8);
        p.setPos(8, y, 8);
        Gates.tick(p);
        require(!Gates.unlocked(p), "unexpected advancement");
        l.setBlock(at, Blocks.WATER.defaultBlockState(), 3);
        require(l.getFluidState(at).is(FluidTags.WATER), "water evaporated at " + y);
      }
      require(l.getBlockState(new BlockPos(8, -2032, 8)).is(Blocks.BEDROCK), "missing bedrock");
      StorageProbe.check(l);
      System.out.println("PROBE Overworld caves, water and no portal unlock through floor");
      return;
    }
    require(portal.getPortalDestination(l, p, origin) == null, "early portal");
    for (int y : new int[] {-1000, -1728, -1776, -1777, -2032}) {
      p.setPos(8, y, 8);
      Gates.tick(p);
      require(
          Gates.unlocked(p) == (y <= -1777)
              && NetherRegion.underground(l, p.blockPosition()) == (y <= -1777),
          "Nether at " + y);
    }
    var down = portal.getPortalDestination(l, p, origin);
    require(down != null && down.newLevel() == l && down.pos().y <= -1777, "wrong descent");
    var up = portal.getPortalDestination(l, p, BlockPos.containing(down.pos()));
    require(up != null && up.newLevel() == l && up.pos().y == 202, "wrong return");
    System.out.println("PROBE Hadal portal unlocks only at -1777");
    for (int y = -68; y >= -2032; y -= 4)
      require(
          source.getNoiseBiome(0, y / 4, 0, climate).is(BiomeTags.IS_NETHER) == (y <= -1777),
          "biome at " + y);
    StorageProbe.check(l);
    ComplexProbe.check(l);
    MechanicsProbe.check(l, p);
  }
}
