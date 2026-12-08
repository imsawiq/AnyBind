package org.sawiq.anybind.client;

import org.lwjgl.sdl.SDLMouse;
import org.sawiq.anybind.bind.Modifier;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

/**
 * Minecraft 26.3 polls input through SDL: {@code InputConstants.isKeyDown} no longer takes a
 * window, and mouse buttons are read from SDL's button mask (buttons are 1-based, bit n-1).
 */
public final class ClientKeyState {

    /** SDL reports a 32-bit button mask; Minecraft only names buttons up to 8. */
    private static final int MAX_POLLABLE_MOUSE_BUTTON = 8;

    private ClientKeyState() {
    }

    public static boolean isKeyDown(Minecraft client, InputConstants.Key key) {
        return switch (key.getType()) {
            case MOUSE -> isMouseButtonDown(key.getValue());
            default -> InputConstants.isKeyDown(key.getValue());
        };
    }

    public static boolean isModifierDown(Minecraft client, Modifier modifier) {
        return InputConstants.isKeyDown(modifier.leftKey())
                || InputConstants.isKeyDown(modifier.rightKey());
    }

    private static boolean isMouseButtonDown(int button) {
        if (button < SDLMouse.SDL_BUTTON_LEFT || button > MAX_POLLABLE_MOUSE_BUTTON) {
            return false;
        }
        return (SDLMouse.SDL_GetMouseState(null, null) & (1 << (button - 1))) != 0;
    }
}
