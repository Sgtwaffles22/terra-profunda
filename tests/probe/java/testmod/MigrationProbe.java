package testmod;

import static testmod.Probe.require;

import java.io.*;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.storage.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Run in two isolated JVMs, with only the legacy jar first and only 3.x in the second. */
final class MigrationProbe {
  private static final Path FILE = Path.of("legacy.nbt");

  static void run(ServerLevel l, boolean capture) {
    try {
      CompoundTag fixture = capture ? new CompoundTag() : Objects.requireNonNull(NbtIo.read(FILE));
      int count = 0;
      for (var r :
          List.of(
              BuiltInRegistries.BLOCK,
              BuiltInRegistries.ITEM,
              BuiltInRegistries.ENTITY_TYPE,
              BuiltInRegistries.BLOCK_ENTITY_TYPE,
              BuiltInRegistries.ARMOR_MATERIAL,
              BuiltInRegistries.STRUCTURE_TYPE,
              BuiltInRegistries.STRUCTURE_PIECE,
              BuiltInRegistries.BIOME_SOURCE,
              net.neoforged.neoforge.registries.NeoForgeRegistries.ATTACHMENT_TYPES,
              l.registryAccess().registryOrThrow(Registries.STRUCTURE),
              l.registryAccess().registryOrThrow(Registries.BIOME))) {
        String registry = r.key().location().toString();
        var ids =
            r.keySet().stream().filter(id -> id.getNamespace().equals("descent")).sorted().toList();
        count += ids.size();
        if (capture) fixture.putString(registry, ids.toString());
        else
          require(
              fixture.getString(registry).equals(ids.toString()), "Registry mismatch " + registry);
      }
      var player =
          new Probe.TestPlayer(l, new com.mojang.authlib.GameProfile(new UUID(1, 2), "Migration"));
      var guide = BuiltInRegistries.ITEM.get(ResourceLocation.parse("descent:field_guide"));
      var pos = new BlockPos(1, -471, 2);
      if (capture) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        require(player.getInventory().countItem(guide) == 1, "legacy book");
        player.getInventory().clearContent();
        fixture.put("player", player.saveWithoutId(new CompoundTag()));
        var items = new ListTag();
        for (var id : BuiltInRegistries.ITEM.keySet())
          if (id.getNamespace().equals("descent"))
            items.add(new ItemStack(BuiltInRegistries.ITEM.get(id)).save(l.registryAccess()));
        fixture.put("stacks", items);
        for (String key : List.of("miner", "iron_sovereign", "lantern_moth")) {
          var mob =
              BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("descent:" + key)).create(l);
          if (mob instanceof net.minecraft.world.entity.npc.AbstractVillager shop) shop.getOffers();
          var tag = new CompoundTag();
          require(mob.save(tag), "legacy mob " + key);
          fixture.put(key, tag);
        }
        l.setBlock(
            pos,
            BuiltInRegistries.BLOCK
                .get(ResourceLocation.parse("descent:workshop"))
                .defaultBlockState(),
            3);
        fixture.put("chunk", ChunkSerializer.write(l, l.getChunk(0, 0)));
        NbtIo.write(fixture, FILE);
      } else {
        player.load(fixture.getCompound("player"));
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedInEvent(player));
        require(player.getInventory().countItem(guide) == 0, "duplicate book");
        for (Tag t : fixture.getList("stacks", Tag.TAG_COMPOUND)) {
          var stack = ItemStack.parse(l.registryAccess(), t).orElseThrow();
          require(
              BuiltInRegistries.ITEM
                  .getKey(stack.getItem())
                  .toString()
                  .equals(((CompoundTag) t).getString("id")),
              "legacy stack");
        }
        for (String key : List.of("miner", "iron_sovereign", "lantern_moth")) {
          var mob = EntityType.loadEntityRecursive(fixture.getCompound(key), l, m -> m);
          require(
              mob != null
                  && BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath().equals(key),
              "legacy entity " + key);
          if (mob instanceof net.minecraft.world.entity.npc.AbstractVillager shop)
            require(shop.getOffers().size() == 6, "legacy trades");
        }
        var copy =
            ChunkSerializer.read(
                l,
                l.getPoiManager(),
                new RegionStorageInfo("probe", l.dimension(), "chunk"),
                l.getChunk(0, 0).getPos(),
                fixture.getCompound("chunk"));
        require(
            BuiltInRegistries.BLOCK
                .getKey(copy.getBlockState(pos).getBlock())
                .getPath()
                .equals("workshop"),
            "legacy workshop");
        require(
            copy instanceof net.minecraft.world.level.chunk.ImposterProtoChunk,
            "legacy full chunk");
        var restored = ((net.minecraft.world.level.chunk.ImposterProtoChunk) copy).getWrapped();
        restored.runPostLoad();
        var workshop = restored.getBlockEntities().get(pos);
        require(
            workshop != null
                && BuiltInRegistries.BLOCK_ENTITY_TYPE
                    .getKey(workshop.getType())
                    .getNamespace()
                    .equals("descent"),
            "legacy workshop data");
      }
      System.out.println(
          "PROBE "
              + (capture ? "captured" : "restored")
              + " legacy "
              + count
              + " IDs, "
              + fixture.getList("stacks", Tag.TAG_COMPOUND).size()
              + " stacks, guide state, three mobs, trades and workshop chunk");
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
