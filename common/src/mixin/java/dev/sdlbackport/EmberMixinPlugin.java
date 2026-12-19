package dev.sdlbackport;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class EmberMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) { InputCompatibility.detectIxeris(LoaderCompat.hasIxeris()); }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.endsWith(".IxerisInputMixin")) return InputCompatibility.ixerisPresent();
        if (mixin.endsWith(".InputBatchMixin") || mixin.endsWith(".EventPollMixin"))
            return InputCompatibility.batchingAllowed();
        return true;
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
