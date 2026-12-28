package descent.inhabitants.client;

import descent.*;
import descent.inhabitants.*;
import java.io.*;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class CitizenRenderers {
  public static void register(IEventBus bus) {
    bus.addListener(CitizenRenderers::renderers);
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MarketScreen::open);
  }

  private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
    for (int i = 0; i < Guild.JOBS.size(); i++) {
      String name = Guild.JOBS.get(i);
      e.registerEntityRenderer(Guild.person(i), ctx -> new Renderer<>(ctx, name, .36f));
    }
  }

  private static ResourceLocation asset(String path) {
    return ResourceLocation.fromNamespaceAndPath("descent", path);
  }

  private static final class Renderer<T extends Mob> extends MobRenderer<T, Creature<T>> {
    private final ResourceLocation texture;

    Renderer(EntityRendererProvider.Context ctx, String id, float shadow) {
      super(ctx, new Creature<>(ctx, id), shadow);
      texture = asset("textures/entity/" + id + ".png");
      var glow = RenderType.eyes(asset("textures/entity/" + id + "_glow.png"));
      addLayer(
          new EyesLayer<T, Creature<T>>(this) {
            @Override
            public RenderType renderType() {
              return glow;
            }
          });
    }

    @Override
    public ResourceLocation getTextureLocation(T mob) {
      return texture;
    }
  }

  private static final class Creature<T extends Mob> extends HierarchicalModel<T> {
    private final Rig rig;

    Creature(EntityRendererProvider.Context ctx, String id) {
      try (var in = ctx.getResourceManager().openAsReader(asset("rigs/" + id + ".json"))) {
        rig = new Rig(id, in);
      } catch (IOException failure) {
        throw new UncheckedIOException("Cannot read " + id, failure);
      }
    }

    @Override
    public ModelPart root() {
      return rig.root;
    }

    @Override
    public void setupAnim(T mob, float stride, float speed, float age, float yaw, float pitch) {
      float partial = Math.clamp(age - mob.tickCount, 0, 1);
      rig.market(
          age + (mob.getId() & 31),
          stride,
          speed,
          (float) Math.toRadians(yaw),
          (float) Math.toRadians(pitch),
          attackTime,
          ((Citizen) mob).greeting(partial),
          -1,
          0,
          0);
    }
  }

  private CitizenRenderers() {}
}
