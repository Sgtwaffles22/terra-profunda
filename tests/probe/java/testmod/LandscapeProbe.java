package testmod;

import static testmod.Probe.require;

import descent.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;

/** Seed zero. Verify generated blocks after carvers, structures and decoration. */
final class LandscapeProbe {
  static void check(ServerLevel level, Strata source) {
    var pos = new BlockPos.MutableBlockPos();
    require(source.geo.enabled, "missing 3.6 terrain");
    var regions = java.util.EnumSet.noneOf(Relief.Region.class);
    var sampler = level.getChunkSource().randomState().sampler();
    for (int x = -4096; x < 4096; x += 32)
      for (int z = -4096; z < 4096; z += 32) {
        regions.add(Relief.region(level.getSeed(), x, z, source.geo));
      }
    require(regions.size() == 7, "geology distribution");
    require(!level.getFluidState(pos.set(149, -582, 3)).is(FluidTags.WATER), "old spillway");
    // Both branches now depend on real terrain. Survey their former crossing
    // and make sure every remaining stream is bedded in solid rock.
    for (int y : new int[] {-264, -762, -1304}) {
      int wet = 0, falls = 0;
      for (int x = 128; x < 176; x++)
        for (int z = -32; z < 48; z++) {
          if (!level.getFluidState(pos.set(x, y, z)).is(FluidTags.WATER)) continue;
          int bed = y - 1;
          while (bed > y - 16 && level.getFluidState(pos.set(x, bed, z)).is(FluidTags.WATER)) bed--;
          for (int j = 0; j < 8; j++)
            require(
                level.getBlockState(pos.set(x, bed - j, z)).isSolid(), "suspended river " + pos);
          wet++;
          if (level.getFluidState(pos.set(x, y + 1, z)).is(FluidTags.WATER)) {
            int roof = y + 1;
            while (roof < y + 50 && level.getFluidState(pos.set(x, roof, z)).is(FluidTags.WATER))
              roof++;
            require(level.getBlockState(pos.set(x, roof, z)).isSolid(), "floating spring " + pos);
            falls++;
          }
        }
      System.out.println(
          "PROBE river " + y + " supported columns " + wet + " anchored falls " + falls);
      require(wet > 0 && wet < 48 * 80, "river and dry banks " + y);
    }
    // A former fixed waterfall site can lie entirely in a cavern. Inspect actual
    // pools and falls, including both ends of each stream.
    int drops = 0, pools = 0;
    for (int cx = -17; cx <= -15; cx++)
      for (int cz = -22; cz <= -20; cz++) {
        var c = level.getChunk(cx, cz);
        for (int x = cx * 16; x < cx * 16 + 16; x++)
          for (int z = cz * 16; z < cz * 16 + 16; z++) {
            boolean falling = false;
            for (int y = -1740; y <= -1658; y++) {
              var state = c.getBlockState(pos.set(x, y, z));
              if (!state.getFluidState().is(FluidTags.LAVA)) continue;
              if (!state.getFluidState().isSource()) falling = true;
              var below = c.getBlockState(pos.set(x, y - 1, z));
              require(!below.isAir(), "unsupported lava " + pos);
              if (!below.getFluidState().is(FluidTags.LAVA)) {
                pools++;
                require(below.isSolid(), "missing pool floor " + pos);
                for (int n = 2; n <= 6; n++)
                  require(
                      c.getBlockState(pos.set(x, y - n, z)).isSolid(), "floating lining " + pos);
              }
              if (falling && state.getFluidState().isSource()) {
                require(
                    c.getBlockState(pos.set(x, y + 1, z)).isSolid(),
                    "missing waterfall ceiling " + pos);
                drops++;
                falling = false;
              }
            }
          }
      }
    System.out.println(
        "PROBE supported pool columns "
            + pools
            + " falls "
            + drops
            + " former site "
            + level.getBlockState(pos.set(38, -1717, 38)));
    require((pools > 0) == source.integrated, "integrated pools");
    require(
        !level.getFluidState(pos.set(38, -1717, 38)).is(FluidTags.LAVA), "old unsupported fall");
    // Seed-zero magma chamber centres. Count only intact falls with a source in
    // the ceiling and an unbroken path down into a pool on rock.
    if (source.integrated) {
      int intact = 0;
      for (int[] xz : new int[][] {{-252, -333}, {-147, -346}, {-348, -245}}) {
        int x = xz[0], z = xz[1];
        var ch = level.getChunk(x >> 4, z >> 4);
        for (int y = -1656; y >= -1730; y--) {
          var fluid = ch.getFluidState(pos.set(x, y, z));
          if (!fluid.is(FluidTags.LAVA) || fluid.isSource()) continue;
          int start = y + 1;
          require(
              ch.getFluidState(pos.set(x, start, z))
                  .isSourceOfType(net.minecraft.world.level.material.Fluids.LAVA),
              "lavafall source");
          require(ch.getBlockState(pos.set(x, start + 1, z)).isSolid(), "lavafall roof");
          while (y > -1740 && ch.getFluidState(pos.set(x, y, z)).is(FluidTags.LAVA)) y--;
          require(start - y >= 12 && ch.getBlockState(pos.set(x, y, z)).isSolid(), "lavafall bed");
          System.out.println("PROBE anchored fall " + x + " " + start + " " + z + " to " + y);
          intact++;
          break;
        }
        if (intact == 2) break;
      }
      require(intact >= 2, "missing anchored fall");
    }
    int crystals = 0;
    // Each nave has four candidate clusters. A river can intersect one side.
    for (int x : new int[] {85, 115})
      for (int z : new int[] {68, 136}) {
        int count = 0;
        for (int y = -960; y <= -726; y++)
          if (level.getBlockState(pos.set(x, y, z)).is(Blocks.AMETHYST_BLOCK)) count++;
        crystals = Math.max(crystals, count);
        System.out.println("PROBE spire at " + x + " " + z + " amethyst=" + count);
      }
    require(crystals >= 12, "giant crystals " + crystals);
    require(level.getBlockState(pos.set(100, -777, 102)).isSolid(), "cathedral crossing");
    require(level.getBlockState(pos.set(128, -749, 122)).isSolid(), "cathedral pillar");
    System.out.println(
        "PROBE three rivers, Nether lava toggle, stone bridge, pillar and "
            + crystals
            + " amethyst blocks");
    if (source.flatOceans) {
      for (int[] site : new int[][] {{-4417, -2510}, {-2383, -4314}, {-3547, 495}}) {
        int x = site[0], z = site[1], y = HadalOcean.seabed(sampler, x, z, source);
        require(y < -100, "missing open ocean at " + x + "," + z);
        for (int dy = 0; dy < 6; dy++)
          require(level.getBlockState(pos.set(x, y - dy, z)).isSolid(), "open marine roof " + pos);
        for (int dy = 1; dy <= 32; dy++)
          require(level.getBlockState(pos.set(x, y + dy, z)).is(Blocks.WATER),
              "protruding marine feature " + pos);
      }
      // The old arch-era chamber centre is now on a 12-block slope. Its
      // six-block roof cannot fit. Check the protected slope AND a full
      // 21-block flooded chamber under the level basin on this same seed.
      require(HadalOcean.seabed(sampler,-4417,-2510,source)==-174
              && level.getBlockState(pos.set(-4417,-194,-2510)).isSolid(),
          "chamber cut through a steep shelf");
      int bed = HadalOcean.seabed(sampler,-1337,-6331,source);
      require(bed == HadalOcean.basinFloor(source), "expected a flat chamber site");
      for(int dy=1;dy<=9;dy++)
        require(level.getBlockState(pos.set(-1337,bed-dy,-6331)).isSolid(),"breached roof "+pos);
      for(int dy=10;dy<=30;dy++)
        require(level.getFluidState(pos.set(-1337,bed-dy,-6331)).is(FluidTags.WATER),
              "missing flooded chamber "+pos);
      require(level.getBlockState(pos.set(-1337,bed-31,-6331)).isSolid(), "chamber floor missing");
      System.out.println("PROBE sealed marine chamber and clear former arch and vent sites");
      return;
    }
    var gallery = new BlockPos(-4417, -550, -2510);
    require(
        level.getFluidState(gallery).is(FluidTags.WATER)
            && level.getBlockState(gallery.above(13)).isSolid(),
        "flooded chamber and ceiling");
    var arch = new BlockPos(-2383, -761, -4314);
    require(
        level.getBlockState(arch).is(Blocks.TUFF)
            && level.getFluidState(arch.below(8)).is(FluidTags.WATER),
        "water beneath arch");
    OceanProbe.anchor(level, source, arch);
    var vent = new BlockPos(-3547, -1018, 495);
    require(level.getBlockState(vent).is(Blocks.BUBBLE_COLUMN), "vent bubbles");
    int d = 1;
    while (d <= 4 && level.getBlockState(vent.below(d)).is(Blocks.BUBBLE_COLUMN)) d++;
    require(d <= 4 && level.getBlockState(vent.below(d)).is(Blocks.MAGMA_BLOCK), "vent base");
    OceanProbe.anchor(level, source, vent.below(d));
    System.out.println("PROBE flooded chamber " + gallery + " arch " + arch + " vent " + vent);
  }
}
