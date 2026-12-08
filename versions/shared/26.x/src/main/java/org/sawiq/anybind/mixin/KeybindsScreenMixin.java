package org.sawiq.anybind.mixin;

import org.sawiq.anybind.bind.Bind;
import org.sawiq.anybind.bind.Modifier;
import org.sawiq.anybind.client.KeyCapture;
import org.sawiq.anybind.client.ClientScreens;
import org.sawiq.anybind.client.Rebuildable;
import org.sawiq.anybind.config.BindConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.EnumSet;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsList;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

@Mixin(KeyBindsScreen.class)
public abstract class KeybindsScreenMixin extends Screen implements Rebuildable {

    private KeybindsScreenMixin() {
        super(null);
    }

    @Override
    public void anybind$rebuild() {
        GameOptionsScreenAccessor self = (GameOptionsScreenAccessor) this;
        KeyBindsList currentList = ((KeybindsScreenAccessor) this).anybind$getControlsList();
        double scroll = currentList == null ? 0.0 : currentList.scrollAmount();

        KeyBindsScreen nextScreen = new KeyBindsScreen(self.anybind$getParent(), self.anybind$getGameOptions());
        ClientScreens.show(minecraft, nextScreen);

        KeyBindsList newList = ((KeybindsScreenAccessor) nextScreen).anybind$getControlsList();
        if (newList != null) {
            newList.setScrollAmount(scroll);
        }
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void anybind$captureKey(KeyEvent keyInput, CallbackInfoReturnable<Boolean> cir) {
        if (!KeyCapture.isCapturing()) {
            return;
        }
        int keyCode = keyInput.key();
        Bind bind = KeyCapture.current();
        if (keyCode == InputConstants.KEY_ESCAPE) {
            KeyCapture.cancel();
        } else if (!Modifier.isModifierKey(keyCode)) {
            bind.addKeyTranslation(InputConstants.getKey(keyInput).getName());
            applyModifiers(bind, keyInput.modifiers());
            BindConfig.get().save();
            KeyCapture.cancel();
        }
        refresh();
        cir.setReturnValue(true);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void anybind$captureMouse(MouseButtonEvent click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
        if (!KeyCapture.isCapturing()) {
            return;
        }
        Bind bind = KeyCapture.current();
        int button = click.button();
        bind.addKeyTranslation(InputConstants.Type.MOUSE.getOrCreate(button).getName());
        applyModifiers(bind, click.modifiers());
        BindConfig.get().save();
        KeyCapture.cancel();
        refresh();
        cir.setReturnValue(true);
    }

    private void applyModifiers(Bind bind, int glfwMods) {
        EnumSet<Modifier> mods = bind.getModifiers();
        mods.clear();
        for (Modifier m : Modifier.values()) {
            if ((glfwMods & m.bit()) != 0) {
                mods.add(m);
            }
        }
    }

    private void refresh() {
        anybind$rebuild();
    }
}
