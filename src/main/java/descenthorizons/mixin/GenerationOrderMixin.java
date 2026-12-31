package descenthorizons.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.core.config.Config;
import com.seibel.distanthorizons.core.generation.queues.WorldGenerationQueue;
import com.seibel.distanthorizons.core.generation.tasks.DataSourceRetrievalTask;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.blockPos.DhBlockPos2D;
import descent.HorizonProgress;
import descenthorizons.HorizonOrder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** DH reorders the waiting map a second time after the tree submits a batch. */
@Mixin(value = WorldGenerationQueue.class, remap = false)
abstract class GenerationOrderMixin {
  @Shadow @Final private IDhServerLevel level;
  @Unique private int descentHorizons$priorityTurns;

  @WrapOperation(
      method = "tryStartNextWorldGenTask",
      at =
          @At(
              value = "INVOKE",
              target =
                  "Ljava/util/concurrent/ConcurrentHashMap;reduceEntries(JLjava/util/function/Function;Ljava/util/function/BiFunction;)Ljava/lang/Object;"))
  private Object descentHorizons$select(
      ConcurrentHashMap<Long, DataSourceRetrievalTask> tasks,
      long split,
      Function<Map.Entry<Long, DataSourceRetrievalTask>, Object> mapper,
      BiFunction<Object, Object, Object> reducer,
      Operation<Object> original,
      @Local(argsOnly = true) DhBlockPos2D focus) {
    var view = HorizonProgress.view();
    if (view == null
        || focus == null
        || level.getServerLevelWrapper() == null
        || !HorizonProgress.owns(level.getServerLevelWrapper().getWrappedMcObject())) {
      return original.call(tasks, split, mapper, reducer);
    }
    boolean surface = Config.Common.WorldGenerator.generatorPlan.get().surfaceGenEnabled;
    boolean preview = view.previewFirst() && surface;
    boolean spread = surface && HorizonProgress.spreading();
    if (descentHorizons$priorityTurns >= (preview || spread ? 3 : 1)) {
      descentHorizons$priorityTurns = 0;
      return original.call(tasks, split, mapper, reducer);
    }
    var priority =
        new HorizonOrder.Priority(
            focus, view.progress(), view.forwardX(), view.forwardZ(), view.vanillaRadius());
    if (!priority.active()) return original.call(tasks, split, mapper, reducer);
    // Choose a real entry, then let DH create its own task pair for that exact entry.
    // Native removal, deduplication, splitting, generation limits and futures remain unchanged.
    int phase = descentHorizons$priorityTurns;
    java.util.function.LongToDoubleFunction rank = spread ? pos -> priority.spreadScore(pos, phase)
        : preview ? priority::previewScore : priority::score;
    var winner =
        tasks.reduceEntries(
            split, (a, b) -> rank.applyAsDouble(a.getKey()) < rank.applyAsDouble(b.getKey()) ? a : b);
    if (winner == null) return null;
    ++descentHorizons$priorityTurns;
    return mapper.apply(winner);
  }
}
