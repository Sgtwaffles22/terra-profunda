package testmod;

import static testmod.Probe.require;

import descent.*;
import descent.api.NetherRegion;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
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
    require(
        source.flatOceans == !Boolean.getBoolean("descentprobe.previous")
            && loaded.flatOceans == source.flatOceans,
        "ocean floor mode lost");
    var older = saved.deepCopy().getAsJsonObject();
    older.remove("flat_oceans");
    var legacy = (Strata) codec.parse(ops, older).getOrThrow();
    require(!legacy.flatOceans, "upgraded an existing world's ocean floor");
    boolean large = Boolean.getBoolean("descentprobe.large");
    require(
        loaded.oceanShape.equals(source.oceanShape) && source.oceanShape.isPresent() == large,
        "ocean shape lost");
    boolean focused = Boolean.getBoolean("descentprobe.oceanOnly");
    WreckSurvey.footprints(l, large, source.flatOceans);
    BlockPos target;
    if (large) target = CoastSurvey.large(l, climate, source, focused);
    else {
      target = new BlockPos(-3264, HadalOcean.seabed(climate, -3264, 6912, source), 6912);
      if (!focused) {
        WreckSurvey.scan(l, source.flatOceans);
        LandscapeProbe.check(l, source);
      }
      CoastSurvey.scan(l, climate, source, focused);
    }
    int best = target.getY();
    System.out.println("PROBE predicted trench " + target);
    require(best == source.seaFloor(), "deepest trench");
    var c = l.getChunkAt(target);
    OceanProbe.check(c);

    // These seed-zero trenches are bare, ice-free sites. Start at the predicted
    // bed, since a stray block in midwater can itself become OCEAN_FLOOR.
    var pos = new BlockPos.MutableBlockPos();
    int water = 0, features = 0, sandColumns = 0;
    for (int x = 0; x < 16; x++)
      for (int z = 0; z < 16; z++) {
        int wx = c.getPos().getMinBlockX() + x, wz = c.getPos().getMinBlockZ() + z;
        int floor = HadalOcean.seabed(climate, wx, wz, source);
        require(floor >= source.seaFloor() && floor < -1650, "trench fixture moved");
        for (int y = floor; y >= floor - 5; y--)
          require(c.getBlockState(pos.set(wx, y, wz)).isSolid(), "leaking floor " + pos);
        if (source.flatOceans && CoastSurvey.checkSand(c, pos, wx, floor, wz)) sandColumns++;
        int highest = floor;
        for (int y = floor + 1; y < l.getSeaLevel(); y++) {
          var state = c.getBlockState(pos.set(wx, y, wz));
          if (state.getFluidState().is(FluidTags.WATER)) {
            water++;
            continue;
          }
          if (source.flatOceans || !state.isSolid())
            throw new AssertionError("uncovered trench column " + pos + " " + state);
          // A second solid run above water might be an arch or a detached island.
          if (y > highest + 1) OceanProbe.anchor(l, source, pos.immutable());
          highest = y;
          features++;
        }
        require(c.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) == highest, "stale floor " + pos);
        require(l.getBiome(pos.set(wx, -1300, wz)).is(BiomeTags.IS_OCEAN), "ocean biome");
      }
    if (source.flatOceans) {
      require(sandColumns > 240, "too few sandy trench columns");
      System.out.println("PROBE sandy trench columns with three layers on rock=" + sandColumns);
    }
    System.out.println(
        "PROBE 256 deep ocean columns, water=" + water + " supported feature blocks=" + features);
    require(
        c.getHeight(Heightmap.Types.OCEAN_FLOOR, target.getX() & 15, target.getZ() & 15) == best,
        "trench depth");
    // Find an actual slope. The center of a trench may be flat across multiple chunks.
    int steepest = 0, sx = 0, sz = 0;
    for (int dx = -10; dx <= 10; dx++)
      for (int dz = -10; dz <= 10; dz++) {
        int x = c.getPos().getMinBlockX() + 16 * dx, z = c.getPos().getMinBlockZ() + 16 * dz;
        int left = HadalOcean.seabed(climate, x - 1, z + 8, source),
            right = HadalOcean.seabed(climate, x, z + 8, source);
        if (Math.max(left, right) < -1000 && Math.abs(left - right) > steepest) {
          steepest = Math.abs(left - right);
          sx = x;
          sz = z;
        }
      }
    require(steepest > 0, "no sloped trench found");
    System.out.println("PROBE trench edge X " + sx + " Z " + sz + " step " + steepest);
    if (source.flatOceans) {
      // A side passage once broke through the exposed face at (-3232, -1393, 6844).
      // Check the entire wall right after carving, then check the decorated chunks below.
      var east = l.getChunk(sx >> 4, sz >> 4, ChunkStatus.CARVERS, true);
      var west = l.getChunk((sx >> 4) - 1, sz >> 4, ChunkStatus.CARVERS, true);
      for (int z = sz; z < sz + 16; z++) {
        int a = HadalOcean.seabed(climate, sx, z, source);
        int b = HadalOcean.seabed(climate, sx - 1, z, source);
        for (int y = Math.min(a, b) + 1; y <= Math.max(a, b); y++) {
          var wall = new BlockPos(a > b ? sx : sx - 1, y, z);
          var state = (a > b ? east : west).getBlockState(wall);
          if (!state.isSolid())
            throw new AssertionError(
                "open carved wall " + wall + " west " + b + " east " + a + " block " + state);
        }
      }
    }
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
        var wall = new BlockPos(a > b ? wx : wx - 1, y, wz);
        var state = l.getBlockState(wall);
        require(
            state.isSolid(),
            "open trench wall " + wall + " west " + b + " east " + a + " block " + state);
        require(
            l.getFluidState(new BlockPos(a > b ? wx - 1 : wx, y, wz)).is(FluidTags.WATER),
            "dry trench wall");
        checked++;
      }
    }
    require(checked > 0, "no stepped terrain across edge");
    System.out.println("PROBE sealed " + checked + " blocks along shared trench wall");
    if (focused) return;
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
    var p = new Probe.TestPlayer(l,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"Diver"));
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
