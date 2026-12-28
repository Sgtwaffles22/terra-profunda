package descent;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class NetherComplexes {
  private NetherComplexes() {}

  public static boolean applies(
      Structure.GenerationContext ctx, Object candidate, ResourceKey<Structure> key) {
    return ctx.biomeSource() instanceof Strata source
        && source.integrated
        && descent.Depth.supported(ctx.heightAccessor().getMinBuildHeight())
        && ctx.registryAccess().registryOrThrow(Registries.STRUCTURE).get(key) == candidate;
  }

  // Leave headroom for the entire complex, including the bastion jigsaw radius.
  // A separate stream preserves vanilla's choice of layout, rotation and piece order.
  public static int height(Structure.GenerationContext ctx) {
    var pos = ctx.chunkPos();
    long salt = pos.x * 341873128712L + pos.z * 132897987541L;
    var random = RandomSource.create(ctx.seed() ^ salt ^ 0x5D4A29E1L);
    if (ctx.biomeSource() instanceof Strata s && s.hadal) return -1852 - random.nextInt(34);
    return -1180 - random.nextInt(641);
  }
}
