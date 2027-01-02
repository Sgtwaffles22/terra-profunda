package terrahorizons.mixin;

import com.seibel.distanthorizons.common.wrappers.worldGeneration.mimicObject.WorldGenStructFeatManager_neoforge;
import terra.DistantWork;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = WorldGenStructFeatManager_neoforge.class, remap = false)
abstract class DistantStructuresMixin implements DistantWork.Structures {}
