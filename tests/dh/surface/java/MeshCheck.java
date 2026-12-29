package testfield;

import com.seibel.distanthorizons.api.enums.config.*;
import com.seibel.distanthorizons.api.interfaces.render.renderDef.*;
import com.seibel.distanthorizons.api.interfaces.render.renderDef.objects.*;
import com.seibel.distanthorizons.common.wrappers.world.ServerLevelWrapper_neoforge;
import com.seibel.distanthorizons.core.config.Config.Client.Advanced.Graphics;
import com.seibel.distanthorizons.core.dataObjects.fullData.sources.FullDataSourceV2;
import com.seibel.distanthorizons.core.dataObjects.transformers.FullDataToRenderDataTransformer;
import com.seibel.distanthorizons.core.util.RenderDataPointUtil;
import com.seibel.distanthorizons.core.wrapperInterfaces.block.IBlockStateWrapper;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import descent.OceanView;
import descent.HorizonProgress;
import com.seibel.distanthorizons.core.pos.DhSectionPos;
import descenthorizons.OceanColumns;
import java.lang.reflect.Proxy;
import net.minecraft.server.level.ServerLevel;

/** DH's real column conversion, using flat colours in place of a display and texture atlas. */
final class MeshCheck {
  private static final AbstractDhApiRenderDefinition NO_GPU = new AbstractDhApiRenderDefinition() {
    public String getName() { return "probe"; }
    public EDhApiDepthDirection getDepthDirection() { return null; }
    public EDhApiDepthRange getDepthRange() { return null; }
    public EDhApiRenderingApi getRenderApi() { return null; }
    public boolean isNativeRenderer() { return false; }
    public IDhApiMetaRenderer getMetaRenderer() { return null; }
    public IDhApiTerrainRenderer getTerrainRenderer() { return null; }
    public IDhApiSsaoRenderer getSsaoRenderer() { return null; }
    public IDhApiFogRenderer getFogRenderer() { return null; }
    public IDhApiFarFadeRenderer getFarFadeRenderer() { return null; }
    public IDhApiAntiAliasRenderer getAntiAliasRenderer() { return null; }
    public IDhApiDebugWireframeRenderer getDebugWireframeRenderer() { return null; }
    public IDhApiVanillaFadeRenderer getVanillaFadeRenderer() { return null; }
    public IDhApiTestTriangleRenderer getTestTriangleRenderer() { return null; }
    public IDhApiGenericRenderer getGenericRenderer() { return null; }
    public IDhApiBlockTextureAtlas getTextureAtlasWrapper() { return null; }
    public IDhApiVertexBufferWrapper createVboWrapper(String name) { return null; }
    public IDhApiTerrainContainerUniformBufferWrapper createLodContainerUniformWrapper() { return null; }
    public IDhApiGenericObjectVertexBufferContainer createGenericObjectVboContainer() { return null; }
  };

  static void run(ServerLevel level, ServerLevelWrapper_neoforge world, FullDataSourceV2 data) {
    var client = (IClientLevelWrapper) Proxy.newProxyInstance(
        IClientLevelWrapper.class.getClassLoader(), new Class<?>[] {IClientLevelWrapper.class},
        (proxy, method, args) -> switch (method.getName()) {
          case "getWrappedMcObject" -> level;
          case "getMinHeight" -> level.getMinBuildHeight();
          case "getDhIdentifier" -> world.getDhIdentifier();
          case "getDimensionType" -> world.getDimensionType();
          case "hasCeiling" -> false;
          case "getBlockColor" -> ((IBlockStateWrapper) args[3]).isLiquid() ? 0x993366ff : 0xff777777;
          default -> throw new AssertionError(method.getName());
        });
    var textures = Graphics.Texture.enableTexturedLods;
    var models = Graphics.Model.enableBlockModels;
    var oldTextures = textures.getApiValue();
    var oldModels = models.getApiValue();
    String textureOwner = textures.getApiUser();
    String modelOwner = models.getApiUser();
    try {
      // Only this disposable test process is headless. Avoid initializing a GPU atlas.
      textures.setApiValueWithoutFiringEvents(false, "probe");
      models.setApiValueWithoutFiringEvents(false, "probe");
      OceanView.clear();
      int cx = DhSectionPos.getMinCornerBlockX(data.getPos()) - 16 * 16;
      int cz = DhSectionPos.getMinCornerBlockZ(data.getPos());
      HorizonProgress.tick(level,cx,cz,0,0,0,12,256,false,false);
      HorizonProgress.client(level);
      try (var original = FullDataToRenderDataTransformer.transformFullDataToRenderSource(
          data, client, NO_GPU, null)) {
        HorizonProgress.tick(level,cx,cz,0,0,0,12,256,false,false);
        int observed=HorizonProgress.covered();
        if (observed <= 0 || !HorizonProgress.stats().contains("0.0 jobs"))
          throw new AssertionError("cached ocean coverage missed or counted as generation");
        OceanView.update(level, true, true, 100);
        try (var mesh = OceanColumns.begin(client);
            var above = FullDataToRenderDataTransformer.transformFullDataToRenderSource(
                data, client, NO_GPU, null)) {
          if (mesh.mode() == 0 || above == null || above.isEmpty())
            throw new AssertionError("missing ocean mesh");
          int zero = -level.getMinBuildHeight();
          for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
              long water = above.getDataPoint(x, z, 0);
              long bed = above.getDataPoint(x, z, 1);
              if (!RenderDataPointUtil.isFluid(water)
                  || RenderDataPointUtil.getYMax(water) != zero + level.getSeaLevel()
                  || RenderDataPointUtil.getYMin(water) != zero + 1
                  || RenderDataPointUtil.isFluid(bed)
                  || RenderDataPointUtil.getYMax(bed) != zero + 1
                  || RenderDataPointUtil.getYMin(bed) != zero
                  || RenderDataPointUtil.getAlpha(bed) != 255)
                throw new AssertionError("missing water or opaque floor at " + x + "," + z);
              for (int i = 2; i < above.maxVerticalSliceCount; ++i)
                if (!RenderDataPointUtil.hasZeroHeight(above.getDataPoint(x, z, i)))
                  throw new AssertionError("extra underwater geometry");
            }
          }
        }
        OceanView.update(level, true, false, 60);
        try (var mesh = OceanColumns.begin(client);
            var dive = FullDataToRenderDataTransformer.transformFullDataToRenderSource(
                data, client, NO_GPU, null)) {
          if (mesh.mode() == 0 || !original.renderDataContainer.equals(dive.renderDataContainer)
              || !original.voidRenderDataContainer.equals(dive.voidRenderDataContainer)
              || RenderDataPointUtil.getYMin(dive.getDataPoint(0, 0, 0)) >= -level.getMinBuildHeight())
            throw new AssertionError("diving failed to restore native DH output");
        }
      }
      HorizonProgress.tick(level,cx,cz,0,0,0,12,256,false,false);
      if (HorizonProgress.covered() <= 0 || !HorizonProgress.stats().contains("0.0 jobs"))
        throw new AssertionError("dive invalidated coverage or inflated generation");
      System.out.println("RESULT cached ocean data counted toward coverage with zero generation jobs");
      System.out.println("RESULT DH conversion 256 surface water columns with opaque Y 0 caps, native dive restored");
    } finally {
      HorizonProgress.reset();
      textures.setApiValueWithoutFiringEvents(oldTextures, textureOwner);
      models.setApiValueWithoutFiringEvents(oldModels, modelOwner);
      OceanView.clear();
    }
  }
}
