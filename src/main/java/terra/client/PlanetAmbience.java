package terra.client;

import terra.Atmosphere;
import terra.Depth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Local shore wash and a quiet reply from the cave. Only sample resident blocks. */
final class PlanetAmbience {
  private static ClientLevel current;
  private static final java.util.Random random = new java.util.Random();
  private static int wait, delay;
  private static SoundEvent echo;

  static void tick(ClientTickEvent.Post event) {
    var mc = Minecraft.getInstance();
    var level = mc.level;
    if (current != level) {
      current = level;
      wait = 60;
      delay = 0;
    }
    if (level == null || mc.player == null || mc.isPaused()) return;
    float gain = Atmosphere.current().ambience() * .01f;
    if (gain <= 0 || mc.player.isUnderWater()) {
      delay = 0;
      return;
    }
    var p = mc.gameRenderer.getMainCamera().getBlockPosition();
    if (delay > 0 && --delay == 0 && p.getY() < -64)
      level.playLocalSound(
          p.getX() - 3,
          p.getY() + 4,
          p.getZ(),
          echo,
          SoundSource.AMBIENT,
          .11f * gain,
          .54f,
          false);
    if (--wait > 0) return;
    wait = 32;
    if (!Depth.hadal(level) || !level.hasChunkAt(p)) return;
    if (p.getY() < -64) {
      var biome = level.getBiome(p).unwrapKey().orElse(null);
      if (biome == null || !biome.location().getNamespace().equals("terra")) return;
      echo =
          switch (biome.location().getPath()) {
            case "crystal_caverns", "opal_galleries" -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case "forgotten_forest", "moss_hollows", "fungal_depths" ->
                SoundEvents.AZALEA_LEAVES_STEP;
            case "magma_fissures", "cinder_sea", "crimson_rift" -> SoundEvents.LAVA_AMBIENT;
            default -> SoundEvents.POINTED_DRIPSTONE_DRIP_WATER;
          };
      level.playLocalSound(
          p.getX() + 4,
          p.getY() + 1,
          p.getZ() - 3,
          echo,
          SoundSource.AMBIENT,
          .32f * gain,
          .74f + random.nextFloat() * .23f,
          false);
      delay = 8 + random.nextInt(8);
      wait = 340 + random.nextInt(480);
      return;
    }
    int y = level.getSeaLevel() - 1;
    if (p.getY() < y || p.getY() > y + 9 || !level.canSeeSky(p)) return;
    for (int n = 0; n < 36; n++) {
      var q = new BlockPos(p.getX() + random.nextInt(17) - 8, y, p.getZ() + random.nextInt(17) - 8);
      if (!level.hasChunkAt(q)
          || !level.getFluidState(q).is(FluidTags.WATER)
          || !level.isEmptyBlock(q.above())) continue;
      if (!level.getBiome(q).is(BiomeTags.IS_OCEAN) && !level.getBiome(q).is(BiomeTags.IS_BEACH))
        continue;
      for (var d : Direction.Plane.HORIZONTAL) {
        var edge = q.relative(d);
        if (!level.hasChunkAt(edge) || !level.getBlockState(edge).isSolid()) continue;
        double x = q.getX() + .5 + .36 * d.getStepX(), z = q.getZ() + .5 + .36 * d.getStepZ();
        level.playLocalSound(
            x,
            y + 1,
            z,
            SoundEvents.WATER_AMBIENT,
            SoundSource.AMBIENT,
            .65f * gain,
            .6f + random.nextFloat() * .3f,
            false);
        if (mc.options.particles().get() != ParticleStatus.MINIMAL)
          for (int i = 0; i < 9; i++)
            level.addParticle(
                ParticleTypes.SPLASH,
                x + random.nextDouble() - .5,
                y + 1.02,
                z + random.nextDouble() - .5,
                0,
                .06,
                0);
        wait = 60 + random.nextInt(85);
        return;
      }
    }
  }
}
