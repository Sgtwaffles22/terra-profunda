package testfield;

import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiGeneratorPlan;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.core.config.Config;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.generation.DhWorldGenerator;
import com.seibel.distanthorizons.core.level.IDhServerLevel;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import com.seibel.distanthorizons.core.util.FullDataPointUtil;
import descent.HorizonProgress;
import descenthorizons.PreviewPermit;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Exercise the native provider at all four common resolutions in a disposable server. */
final class StartupCheck {
  static void run(IDhServerLevel dh) {
    Object world = dh.getServerLevelWrapper().getWrappedMcObject();
    var plan = Config.Common.WorldGenerator.generatorPlan;
    var previous = plan.getApiValue();
    var owner = plan.getApiUser();
    var generator = new DhWorldGenerator(dh);
    // Four nested footprints. The smallest would normally generate 16 detailed chunks.
    try (var executor = Executors.newSingleThreadExecutor()) {
      plan.setApiValue(EDhApiGeneratorPlan.SURFACE_ONLY, "startup fixture");
      HorizonProgress.tick(world, 0, 0, 0, 0, 0, 12, 256, false, false);
      for (int detail = 0; detail <= 3; ++detail) {
        int width = 4 << detail;
        int x = -32 / width, z = 32 / width;
        try (var data = FullDataSourceV2.createEmpty(DhSectionPos.encode((byte) (6+detail), x, z))) {
          int[] calls = {0};
          generator.generateLod(x * width, z * width, x, z, (byte) detail, data,
              EDhApiDistantGeneratorMode.FEATURES, executor, result -> ++calls[0])
              .get(45, TimeUnit.SECONDS);
          if (calls[0] != 1) throw new AssertionError("generator callback " + calls[0]);
          for (int a = 0; a < 64; ++a) {
            for (int b = 0; b < 64; ++b) {
              // DH 3.5 adds approximate features at its finest preview resolution.
              // The native rough generator uses SURFACE if those features are unavailable.
              byte step = data.columnGenerationSteps.getByte(64*a+b);
              if (step != EDhApiWorldGenerationStep.SURFACE.value
                  && !(detail == 0 && step == EDhApiWorldGenerationStep.ROUGH_FEATURES.value))
                throw new AssertionError("wrong preview step " + step + " at " + detail);
              var col = data.tryGetColumnAtRelPos(a,b);
              if (col == null || col.longStream().noneMatch(point ->
                  !data.mapping.getBlockStateWrapper(FullDataPointUtil.getId(point)).isAir()))
                throw new AssertionError("empty surface " + detail);
            }
          }
          System.out.println("RESULT native preview detail=" + detail
              + " step=" + data.columnGenerationSteps.getByte(0));
          PreviewPermit.sample(world, data, true);
          PreviewPermit.sample(world, data, true);
          if (HorizonProgress.covered() != width * width)
            throw new AssertionError("coverage " + HorizonProgress.covered() + " at " + width);
        }
      }
      var detailed = DhWorldGenerator.class.getDeclaredMethod("chunkGenAllowedForDetailLevel", byte.class);
      detailed.setAccessible(true);
      if ((boolean) detailed.invoke(null, (byte)0)) throw new AssertionError("early detail");
      plan.setApiValue(EDhApiGeneratorPlan.SURFACE_THEN_CHUNKS, "startup fixture");
      if (!(boolean) detailed.invoke(null, (byte)0) || (boolean) detailed.invoke(null, (byte)1))
        throw new AssertionError("failed to recover two-pass generation");
      System.out.println("RESULT DH surface plan: 16384 non-air samples, 1024 unique positions, two-pass recovery");
    } catch (Exception e) {
      throw new AssertionError(e);
    } finally {
      HorizonProgress.reset();
      plan.setApiValue(previous, owner);
      generator.close();
    }
  }
}
