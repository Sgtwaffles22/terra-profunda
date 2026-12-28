package descent.industry;

import descent.*;
import descent.api.Links;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.items.ItemStackHandler;

/** One paid shipment in flight per destination. Never request a ticket for the other town. */
public final class Orders extends SavedData {
  private final Map<BlockPos, UUID> owners = new HashMap<>();
  private final Map<BlockPos, BlockPos> towns = new HashMap<>();
  private final Set<BlockPos> pending = new HashSet<>();

  private static Orders get(ServerLevel l) {
    return l.getDataStorage()
        .computeIfAbsent(new Factory<>(Orders::new, Orders::read), "descent_orders");
  }

  private static Orders read(CompoundTag t, HolderLookup.Provider lookup) {
    var o = new Orders();
    for (var element : t.getList("Offices", Tag.TAG_COMPOUND)) {
      var row = (CompoundTag) element;
      var key = BlockPos.of(row.getLong("At"));
      o.owners.put(key, row.getUUID("Owner"));
      o.towns.put(key, BlockPos.of(row.getLong("Town")));
      if (row.getBoolean("Parcel")) o.pending.add(key);
    }
    return o;
  }

  public CompoundTag save(CompoundTag t, HolderLookup.Provider lookup) {
    var rows = new ListTag();
    owners.forEach(
        (pos, id) -> {
          var row = new CompoundTag();
          row.putLong("At", pos.asLong());
          row.putUUID("Owner", id);
          row.putLong("Town", towns.get(pos).asLong());
          row.putBoolean("Parcel", pending.contains(pos));
          rows.add(row);
        });
    t.put("Offices", rows);
    return t;
  }

  static void bind(ServerPlayer user, Industry.Works w, ItemStack bill) {
    var l = user.serverLevel();
    var at = w.getBlockPos();
    var book = get(l);
    if (w.town == null || !Gates.active(l)) {
      Industry.say(user, "Claim a workshop inside a settlement");
      return;
    }
    var info = bill.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    if (!info.contains("Destination")) {
      book.owners.put(at, w.owner);
      book.towns.put(at, w.town);
      book.setDirty();
      CustomData.update(
          DataComponents.CUSTOM_DATA, bill, t -> t.putLong("Destination", at.asLong()));
      Industry.say(user, "Receiving office  " + at.toShortString() + "  •  use at source");
      return;
    }
    var target = BlockPos.of(info.getLong("Destination"));
    if (at.equals(target)) {
      w.route = null;
      Industry.say(user, "Outbound contract cleared");
    } else if (!w.owner.equals(book.owners.get(target)) || w.town.equals(book.towns.get(target))) {
      Industry.say(user, "Choose another settlement you own");
      return;
    } else {
      w.route = target;
      Industry.say(user, "Supply eight iron ingots  →  " + target.toShortString());
      w.wake(10);
    }
    w.setChanged();
    CustomData.update(DataComponents.CUSTOM_DATA, bill, t -> t.remove("Destination"));
  }

  static boolean service(ServerLevel l, Industry.Works w, ItemStackHandler stock) {
    if (w.owner == null || w.town == null) return false;
    var book = get(l);
    var pos = w.getBlockPos();
    if (book.pending.contains(pos) && w.owner.equals(book.owners.get(pos))) {
      var shipment = new ItemStack(Items.IRON_INGOT, 6);
      if (stock.insertItem(5, shipment, true).isEmpty()) {
        stock.insertItem(5, shipment, false);
        book.pending.remove(pos);
        book.setDirty();
      }
    }
    if (w.route == null || stock.getStackInSlot(2).getCount() < 8) return false;
    if (!w.owner.equals(book.owners.get(w.route)) || w.town.equals(book.towns.get(w.route))) {
      w.route = null;
      w.setChanged();
      return false;
    }
    var pay = new ItemStack(Items.EMERALD);
    if (book.pending.contains(w.route) || !stock.insertItem(4, pay, true).isEmpty()) {
      w.status = "Waiting for receiving office";
      return true;
    }
    stock.extractItem(2, 8, false);
    stock.insertItem(4, pay, false);
    book.pending.add(w.route);
    book.setDirty();
    w.status = "Contract shipped";
    if (l.hasChunkAt(w.route) && l.getBlockEntity(w.route) instanceof Industry.Works destination)
      destination.wake(10);
    if (l.getPlayerByUUID(w.owner) instanceof ServerPlayer p) Links.note(p, "shipped");
    return true;
  }

  static void remove(ServerLevel l, Industry.Works w) {
    if (w.town == null) return;
    var book = get(l);
    var pos = w.getBlockPos();
    if (book.pending.remove(pos))
      net.minecraft.world.level.block.Block.popResource(l, pos, new ItemStack(Items.IRON_INGOT, 6));
    book.owners.remove(pos);
    book.towns.remove(pos);
    book.setDirty();
  }
}
