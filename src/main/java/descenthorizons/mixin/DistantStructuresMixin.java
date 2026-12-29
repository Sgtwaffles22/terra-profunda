package descenthorizons.mixin;

import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.WorldGenStructFeatManager_neoforge;
import descent.DistantWork;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = WorldGenStructFeatManager_neoforge.class, remap = false)
abstract class DistantStructuresMixin implements DistantWork.Structures {}
