package descent.industry;

import descent.*;
import descent.api.Links;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;

final class RailLog {
  static void line(ServerPlayer p, BlockPos a, BlockPos b) {
    if (Links.log == null) return;
    var t = Links.log.read(p);
    String key = "rail." + a.asLong();
    if (!t.contains(key) && t.getInt("Lines") >= 32) return;
    if (!t.contains(key)) t.putInt("Lines", t.getInt("Lines") + 1);
    t.putLong(key, b.asLong());
    Links.log.sync(p);
  }

  static void town(ServerPlayer p, Industry.Works yard) {
    if (Links.log == null) return;
    var t = Links.log.read(p);
    String key = "works." + yard.town.asLong();
    if (!t.contains(key) && t.getInt("Works") >= 64) return;
    if (!t.contains(key)) t.putInt("Works", t.getInt("Works") + 1);
    t.putInt(key, yard.depth);
    Links.log.sync(p);
  }
}
