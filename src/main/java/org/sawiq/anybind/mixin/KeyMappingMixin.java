package org.sawiq.anybind.mixin;

import org.sawiq.anybind.bind.Bind;
import org.sawiq.anybind.client.KeybindText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.function.Supplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

// KeybindContents keeps the supplier and calls it on every getString/render, so the lookup
// has to stay lazy: binds can be renamed or rebound after the component was created.
@Mixin(KeyMapping.class)
public class KeyMappingMixin {

    @Inject(method = "createNameSupplier", at = @At("HEAD"), cancellable = true)
    private static void anybind$resolveBindName(String name, CallbackInfoReturnable<Supplier<Component>> cir) {
        if (name.startsWith(Bind.KEYBIND_PREFIX)) {
            cir.setReturnValue(() -> KeybindText.describe(name));
        }
    }
}
