package zip.linuxaddict.georestrict.mod.mixin;

import com.mojang.brigadier.CommandDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import zip.linuxaddict.georestrict.mod.NativeCommands;

@Mixin(targets = "net.minecraft.commands.Commands", remap = false)
public abstract class ModernCommandsMixin {
    @Inject(method = "registerVanillaCommands", at = @At("RETURN"), remap = false)
    private static void georestrict$registerCommands(
        CommandDispatcher<?> dispatcher,
        @Coerce Object selection,
        @Coerce Object context,
        CallbackInfo callback
    ) {
        NativeCommands.registerLazy(dispatcher);
    }
}
