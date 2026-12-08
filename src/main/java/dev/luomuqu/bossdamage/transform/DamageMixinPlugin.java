package dev.luomuqu.bossdamage.transform;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.IClassBytecodeProvider;
import org.spongepowered.asm.service.MixinService;
import java.util.List;
import java.util.Set;

/** No Minecraft classes are resolved while Mixin is preparing target metadata. */
public final class DamageMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetName, String mixinName) {
        return supportsTarget(MixinService.getService().getBytecodeProvider(), targetName, mixinName);
    }

    static boolean supportsTarget(IClassBytecodeProvider provider, String targetName, String mixinName) {
        try {
            // Forge/ModLauncher rejects runTransformers=false. The default overload requests
            // supported transformed bytecode without loading or initializing the target class.
            ClassNode node = provider.getClassNode(targetName);
            if (mixinName.endsWith(".CompassTeleportMixin")) return CompassTeleportPatcher.supports(node);
            return node.methods.stream().anyMatch(m -> DamagePatcher.sourceSlot(m) >= 0);
        } catch (ClassNotFoundException | java.io.IOException absent) {
            return false;
        }
    }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {}
    @Override public void postApply(String targetName, ClassNode target, String mixinName, IMixinInfo info) {
        if (mixinName.endsWith(".CompassTeleportMixin")) CompassTeleportPatcher.patch(target);
        else DamagePatcher.patch(target);
    }
}
