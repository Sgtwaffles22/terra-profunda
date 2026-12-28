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
    int highest = 0, falls = 0;
    for (int x = -4096; x < 4096; x += 32)
      for (int z = -4096; z < 4096; z += 32) {
        regions.add(Relief.region(level.getSeed(), x, z, source.geo));
        int h = Relief.height(level.getSeed(), x, z, 90, source.geo);
        highest = Math.max(highest, h);
        if (h < 72) falls++;
        require(h >= 63 && h <= 301, "surface out of bounds");
      }
    require(regions.size() == 7 && highest >= 200 && falls > 100, "landscape distribution");
    var sampler = level.getChunkSource().randomState().sampler();
    int rough = Relief.distant(source, sampler, level.getSeed(), -2776, 7353, 42);
    require(rough > 63, "missing DH island " + rough);
    require(
        Relief.distant(source, sampler, level.getSeed(), -3264, 6912, 37) == -33, "DH deep water");
    int riverX = 149;
    require(level.getFluidState(pos.set(riverX, -582, 3)).is(FluidTags.WATER), "linked spillway");
    System.out.println(
        "PROBE seven geological regions, highest reference "
            + highest
            + " valleys "
            + falls
            + " DH island "
            + rough
            + " spillway "
            + pos);
    for (int[] point : new int[][] {{25, -264, 48}, {21, -762, 113}, {17, -1304, 121}}) {
      int wet = 0;
      for (int i = 0; i <= 31; i++)
        if (level.getFluidState(pos.set(point[0], point[1] + i, point[2])).is(FluidTags.WATER))
          wet++;
      require(wet >= 30, "waterfall " + pos + " wet=" + wet);
    }
    require(
        level.getFluidState(pos.set(38, -1717, 38)).is(FluidTags.LAVA) == source.integrated,
        "magma waterfall mode");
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
        "PROBE three waterfalls, Nether lava toggle, stone bridge, pillar and "
            + crystals
            + " amethyst blocks");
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
    var vent = new BlockPos(-3547, -1018, 495);
    require(level.getBlockState(vent).is(Blocks.BUBBLE_COLUMN), "vent bubbles");
    boolean magma = false;
    for (int d = 1; d <= 4; d++) magma |= level.getBlockState(vent.below(d)).is(Blocks.MAGMA_BLOCK);
    require(magma, "vent base");
    System.out.println("PROBE flooded chamber " + gallery + " arch " + arch + " vent " + vent);
  }
}
