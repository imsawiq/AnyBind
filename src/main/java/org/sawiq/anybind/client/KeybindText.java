package org.sawiq.anybind.client;

import com.mojang.blaze3d.platform.InputConstants;
import org.sawiq.anybind.bind.Bind;
import org.sawiq.anybind.config.BindConfig;
import net.minecraft.network.chat.Component;

public final class KeybindText {

    private KeybindText() {
    }

    public static Component describe(String keybindName) {
        Bind bind = BindConfig.get().findByKeybindName(keybindName);
        if (bind == null) {
            // same fallback as vanilla for an unknown keybind
            return Component.translatable(keybindName);
        }
        if (!bind.isBound()) {
            return InputConstants.UNKNOWN.getDisplayName();
        }
        return Component.literal(bind.comboDisplay());
    }
}
