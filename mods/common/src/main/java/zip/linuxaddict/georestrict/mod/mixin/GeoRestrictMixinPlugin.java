package zip.linuxaddict.georestrict.mod.mixin;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

public final class GeoRestrictMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> own, Set<String> other) {}
    @Override public List<String> getMixins() {
        boolean intermediary = getClass().getClassLoader().getResource("net/minecraft/class_3248.class") != null;
        if (intermediary) return List.of("ServerLifecycleMixin", "IntermediaryLoginMixin");
        if (usesModernCommandRegistration()) {
            return List.of("ServerLifecycleMixin", "NamedLoginMixin", "ModernCommandsMixin");
        }
        return List.of("ServerLifecycleMixin", "NamedLoginMixin");
    }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}

    private static boolean usesModernCommandRegistration() {
        try {
            ClassNode commands = MixinService.getService().getBytecodeProvider()
                .getClassNode("net.minecraft.commands.Commands");
            boolean hasRegisterVanilla = false;
            boolean hasDispatcherGetter = false;
            for (MethodNode method : commands.methods) {
                if (method.name.equals("registerVanillaCommands")) hasRegisterVanilla = true;
                if (method.desc.equals("()Lcom/mojang/brigadier/CommandDispatcher;")) hasDispatcherGetter = true;
            }
            return hasRegisterVanilla && !hasDispatcherGetter;
        } catch (IOException | ClassNotFoundException ignored) {
            return false;
        }
    }
}
