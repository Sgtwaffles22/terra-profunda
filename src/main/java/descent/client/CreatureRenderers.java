package descent.client;

import descent.*;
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

public final class CreatureRenderers {
  public static void register(IEventBus bus) {
    bus.addListener(CreatureRenderers::renderers);
    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MarketScreen::open);
  }

  private static void renderers(EntityRenderersEvent.RegisterRenderers e) {
    e.registerEntityRenderer(Wildlife.MOTH.get(), ctx -> new Renderer<>(ctx, "lantern_moth", .16f));
    e.registerEntityRenderer(
        Wildlife.GRAZER.get(), ctx -> new Renderer<>(ctx, "shale_grazer", .54f));
    e.registerEntityRenderer(
        Wildlife.HUNTER.get(), ctx -> new Renderer<>(ctx, "gloam_stalker", .43f));
    for (int i = 0; i < Guild.JOBS.size(); i++) {
      String name = Guild.JOBS.get(i);
      e.registerEntityRenderer(Guild.person(i), ctx -> new Renderer<>(ctx, name, .36f));
    }
    for (int i = 0; i < Guild.FOES.size(); i++) {
      String name = Guild.FOES.get(i);
      e.registerEntityRenderer(
          Guild.foe(i),
          ctx -> new Renderer<>(ctx, name, name.equals("iron_sovereign") ? .94f : .4f));
    }
    e.registerEntityRenderer(
        Denizens.WEAVER.get(), ctx -> new Renderer<>(ctx, "frost_weaver", .67f));
    e.registerEntityRenderer(Denizens.EMBER.get(), ctx -> new Renderer<>(ctx, "ember_wisp", .34f));
    e.registerEntityRenderer(
        Denizens.FOREMAN.get(), ctx -> new Renderer<>(ctx, "lost_foreman", .55f));
    e.registerEntityRenderer(Denizens.KING.get(), ctx -> new Renderer<>(ctx, "cinder_king", .56f));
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
      if (mob instanceof Citizen || mob instanceof Invader) {
        rig.market(
            age + (mob.getId() & 31),
            stride,
            speed,
            (float) Math.toRadians(yaw),
            (float) Math.toRadians(pitch),
            attackTime,
            mob instanceof Citizen c ? c.greeting(partial) : 0,
            mob instanceof Invader a ? a.steam(partial) : -1,
            mob instanceof Invader a ? a.plates() : 0,
            mob instanceof Invader a ? a.phase() : 0);
        return;
      }
      float wave = mob instanceof Denizens.Keeper boss ? boss.waveTime(partial) : -1;
      boolean ember = mob instanceof Denizens.Ember;
      float dodge =
          ember ? (float) Math.min(1, mob.getDeltaMovement().horizontalDistance() * 1.6) : 0;
      rig.pose(
          age + (mob.getId() & 63),
          stride,
          speed,
          (float) Math.toRadians(yaw),
          (float) Math.toRadians(pitch),
          attackTime,
          wave,
          ember && mob.isOnFire(),
          dodge);
    }
  }

  private CreatureRenderers() {}
}
