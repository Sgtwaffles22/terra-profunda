package descenthorizons.mixin;

import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.DhLitWorldGenRegion_neoforge;
import descent.DistantWork;
import org.spongepowered.asm.mixin.Mixin;

// Identify DH scratch regions for gameplay exclusions. Leave all write heights to DH.
@Mixin(value = DhLitWorldGenRegion_neoforge.class, remap = false)
abstract class DistantRegionMixin implements DistantWork.Region {}
