package descenthorizons.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Check mod metadata before the VM resolves any optional DH classes. */
public final class HorizonsPlugin implements IMixinConfigPlugin {
  private boolean compatible;

  public void onLoad(String pkg) {
    var list = LoadingModList.get();
    compatible = list != null && list.getMods().stream().anyMatch(m ->
        m.getModId().equals("distanthorizons") && m.getVersion().toString().equals("3.5.0"));
  }

  public boolean shouldApplyMixin(String target, String mixin) { return compatible; }
  public String getRefMapperConfig() { return null; }
  public void acceptTargets(Set<String> mine, Set<String> others) {}
  public List<String> getMixins() { return null; }
  public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
  public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
