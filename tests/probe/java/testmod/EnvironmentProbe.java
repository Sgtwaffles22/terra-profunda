package testmod;

import static testmod.Probe.require;

import descent.NetherView;
import java.util.Optional;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.*;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;

final class EnvironmentProbe {
  static void check(ServerLevel level) throws ReflectiveOperationException {
    String root = "testmod.probe.client.";
    var models = Class.forName(root + "renderer.entity.EntityRenderers");
    var renderers = (java.util.Map<?, ?>) models.getMethod("createEntityRenderers").invoke(null);
    var keys = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
    for (var entry :
        java.util.Map.of(
                "lift",
                "block_display",
                "frost_weaver",
                "spider",
                "ember_wisp",
                "blaze",
                "lost_foreman",
                "zombie",
                "cinder_king",
                "zombie")
            .entrySet()) {
      var key =
          keys.get(net.minecraft.resources.ResourceLocation.parse("descent:" + entry.getKey()));
      var original =
          keys.get(net.minecraft.resources.ResourceLocation.parse("minecraft:" + entry.getValue()));
      require(renderers.containsKey(key), "unregistered " + key);
      var map = (java.util.Map<Object, Object>) renderers;
      map.put(original, original);
      models.getMethod("validateRegistrations").invoke(null);
      require(map.get(key) == original, "wrong renderer " + key);
    }
    System.out.println("PROBE client renderer registration for lift, creatures and bosses");
    var camera = Class.forName(root + "Camera");
    var fog = Class.forName(root + "renderer.DimensionSpecialEffects$OverworldEffects");
    var light = Class.forName(root + "renderer.LightTexture");
    var clock = Class.forName(root + "renderer.item.ItemProperties$1");
    var music = Class.forName(root + "Minecraft");
    var compass =
        Class.forName(root + "renderer.item.ItemProperties")
            .getDeclaredMethod("lambda$static$11", Level.class, ItemStack.class, Entity.class);
    compass.setAccessible(true);
    var linked = new ItemStack(Items.COMPASS);
    var target = GlobalPos.of(Level.OVERWORLD, new BlockPos(42, -1234, 1));
    linked.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(target), true));
    var view = fog.getConstructor().newInstance();
    for (int y : new int[] {-999, -1000, -2000, -2001, -999}) {
      boolean hot = y <= -1000 && y >= -2000;
      Object eye = camera.getConstructor(BlockPos.class).newInstance(new BlockPos(0, y, 0));
      camera
          .getMethod(
              "setup", BlockGetter.class, Entity.class, boolean.class, boolean.class, float.class)
          .invoke(eye, level, null, false, false, 0f);
      require(NetherView.active() == hot, "camera " + y);
      require(
          (boolean) fog.getMethod("isFoggyAt", int.class, int.class).invoke(view, 0, 0) == hot,
          "fog");
      Vec3 red = new Vec3(1, 0, 0);
      require(
          fog.getMethod("getBrightnessDependentFogColor", Vec3.class, float.class)
                  .invoke(view, red, 0f)
                  .equals(red)
              == hot,
          "fog brightness");
      float ambient =
          (float)
              light
                  .getMethod("updateLightTexture", DimensionType.class)
                  .invoke(light.getConstructor().newInstance(), level.dimensionType());
      require(Math.abs(ambient - (hot ? 0.1f : 0f)) < 0.001, "ambient " + ambient);
      require(
          (boolean)
                  clock
                      .getMethod("unclampedCall", DimensionType.class)
                      .invoke(clock.getConstructor().newInstance(), level.dimensionType())
              != hot,
          "clock");
      require(
          (compass.invoke(null, level, new ItemStack(Items.COMPASS), null) == null) == hot,
          "compass");
      require(target.equals(compass.invoke(null, level, linked, null)), "lodestone target");
      require(
          music
                  .getMethod("getSituationalMusic", Level.class)
                  .invoke(music.getConstructor().newInstance(), level)
              == (hot ? Level.NETHER : Level.OVERWORLD),
          "biome selection");
      if (y == -2000) {
        camera.getMethod("reset").invoke(eye);
        require(!NetherView.active(), "camera reset");
      }
    }
    System.out.println("PROBE camera, fog, light, clock, compass, lodestone and music selection");
  }
}
